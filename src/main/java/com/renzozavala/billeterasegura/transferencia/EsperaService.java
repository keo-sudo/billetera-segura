package com.renzozavala.billeterasegura.transferencia;

import com.renzozavala.billeterasegura.cuenta.Cuenta;
import com.renzozavala.billeterasegura.cuenta.CuentaService;
import com.renzozavala.billeterasegura.error.CuentaNoEncontradaException;
import com.renzozavala.billeterasegura.libro.Asiento;
import com.renzozavala.billeterasegura.libro.AsientoRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EsperaService {

    private final TransferenciaRepository transferencias;
    private final CuentaService cuentas;
    private final AsientoRepository asientos;
    private final Duration tiempo;
    private final BigDecimal montoMinimo;

    public EsperaService(
            TransferenciaRepository transferencias,
            CuentaService cuentas,
            AsientoRepository asientos,
            @Value("${app.espera.tiempo}") Duration tiempo,
            @Value("${app.espera.monto-minimo}") BigDecimal montoMinimo) {
        this.transferencias = transferencias;
        this.cuentas = cuentas;
        this.asientos = asientos;
        this.tiempo = tiempo;
        this.montoMinimo = montoMinimo;
    }

    /** Todos los envios esperan desde el monto minimo, para poder deshacerlos. */
    public boolean debeEsperar(BigDecimal monto) {
        return monto.compareTo(montoMinimo) >= 0;
    }

    public Instant horaDeLlegada() {
        return Instant.now().plus(tiempo).truncatedTo(ChronoUnit.MICROS);
    }

    /** Entrega el dinero. Si alguien lo deshizo un instante antes, no hace nada. */
    @Transactional
    public void completar(UUID id) {
        UUID destinoId = transferencias.buscarDestinoId(id).orElseThrow(EsperaService::noExiste);
        Transferencia envio = bloquear(id);
        if (envio.getEstado() == EstadoTransferencia.EN_ESPERA) {
            entregar(envio, destinoId);
        }
    }

    /** Quien envia confirma que no se equivoco y no quiere esperar. No sirve para los retenidos. */
    @Transactional
    public Transferencia entregarYa(UUID id, UUID usuarioId) {
        UUID origenId = transferencias.buscarOrigenId(id).orElseThrow(EsperaService::noExiste);
        comprobarQueEsSuyo(origenId, usuarioId);
        UUID destinoId = transferencias.buscarDestinoId(id).orElseThrow(EsperaService::noExiste);

        Transferencia envio = bloquear(id);
        if (envio.getEstado() == EstadoTransferencia.EN_ESPERA) {
            entregar(envio, destinoId);
        } else if (envio.getEstado() != EstadoTransferencia.COMPLETADA) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este envío no se puede entregar");
        }
        return envio;
    }

    /** Devuelve el dinero a quien lo envio, si todavia no llego. Tambien cancela un envio retenido. */
    @Transactional
    public Transferencia deshacer(UUID id, UUID usuarioId) {
        UUID origenId = transferencias.buscarOrigenId(id).orElseThrow(EsperaService::noExiste);
        comprobarQueEsSuyo(origenId, usuarioId);

        Transferencia envio = bloquear(id);
        boolean aTiempo = envio.getEstado() == EstadoTransferencia.RETENIDA
                || (envio.getEstado() == EstadoTransferencia.EN_ESPERA
                        && Instant.now().isBefore(envio.getLlegaEn()));
        if (!aTiempo) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este envío ya no se puede deshacer");
        }

        devolver(envio, origenId, EstadoTransferencia.DESHECHA);
        return envio;
    }

    void entregar(Transferencia envio, UUID destinoId) {
        Cuenta destino = cuentas.buscarParaMover(destinoId);
        destino.depositar(envio.getMonto());
        asientos.save(Asiento.entrada(destinoId, envio.getId(), envio.getMonto()));
        envio.cambiarEstado(EstadoTransferencia.COMPLETADA);
    }

    void devolver(Transferencia envio, UUID origenId, EstadoTransferencia nuevo) {
        Cuenta origen = cuentas.buscarParaMover(origenId);
        origen.depositar(envio.getMonto());
        asientos.save(Asiento.devolucion(origenId, envio.getId(), envio.getMonto()));
        envio.cambiarEstado(nuevo);
    }

    // Completar y deshacer bloquean la misma fila: si coinciden, uno espera y ve lo que hizo el otro.
    Transferencia bloquear(UUID id) {
        return transferencias.buscarYBloquear(id).orElseThrow(EsperaService::noExiste);
    }

    private void comprobarQueEsSuyo(UUID origenId, UUID usuarioId) {
        try {
            cuentas.comprobarDueno(origenId, usuarioId);
        } catch (CuentaNoEncontradaException e) {
            // Mismo mensaje que si el envio no existiera, para no dar pistas.
            throw noExiste();
        }
    }

    static ResponseStatusException noExiste() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe ese envío");
    }
}