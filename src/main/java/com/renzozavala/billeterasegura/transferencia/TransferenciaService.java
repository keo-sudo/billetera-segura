package com.renzozavala.billeterasegura.transferencia;

import com.renzozavala.billeterasegura.antifraude.Antifraude;
import com.renzozavala.billeterasegura.antifraude.EvaluadorRiesgo.Envio;
import com.renzozavala.billeterasegura.antifraude.EvaluadorRiesgo.Resultado;
import com.renzozavala.billeterasegura.cuenta.Cuenta;
import com.renzozavala.billeterasegura.cuenta.CuentaService;
import com.renzozavala.billeterasegura.demo.GruposDemo;
import com.renzozavala.billeterasegura.error.CuentaNoEncontradaException;
import com.renzozavala.billeterasegura.error.MismaCuentaException;
import com.renzozavala.billeterasegura.error.SaldoInsuficienteException;
import com.renzozavala.billeterasegura.guardian.GuardianService;
import com.renzozavala.billeterasegura.libro.Asiento;
import com.renzozavala.billeterasegura.libro.AsientoRepository;
import com.renzozavala.billeterasegura.pin.ModoEmergencia;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TransferenciaService {

    private final CuentaService cuentas;
    private final TransferenciaRepository transferencias;
    private final AsientoRepository asientos;
    private final Antifraude antifraude;
    private final EsperaService espera;
    private final ModoEmergencia emergencia;
    private final GuardianService guardianes;
    private final GruposDemo grupos;

    public TransferenciaService(
            CuentaService cuentas,
            TransferenciaRepository transferencias,
            AsientoRepository asientos,
            Antifraude antifraude,
            EsperaService espera,
            ModoEmergencia emergencia,
            GuardianService guardianes,
            GruposDemo grupos) {
        this.cuentas = cuentas;
        this.transferencias = transferencias;
        this.asientos = asientos;
        this.antifraude = antifraude;
        this.espera = espera;
        this.emergencia = emergencia;
        this.guardianes = guardianes;
        this.grupos = grupos;
    }

    /** Todo ocurre en una transaccion: si un paso falla, no se guarda ninguno. */
    @Transactional
    public Transferencia transferir(UUID claveEnvio, CrearTransferenciaRequest datos) {
        UUID origenId = datos.cuentaOrigenId();
        UUID destinoId = datos.cuentaDestinoId();
        if (origenId.equals(destinoId)) {
            throw new MismaCuentaException();
        }

        // Siempre se bloquean en el mismo orden, para que dos envios cruzados no se traben.
        boolean origenPrimero = origenId.compareTo(destinoId) < 0;
        Cuenta primera = cuentas.buscarParaMover(origenPrimero ? origenId : destinoId);
        Cuenta segunda = cuentas.buscarParaMover(origenPrimero ? destinoId : origenId);
        Cuenta origen = origenPrimero ? primera : segunda;
        Cuenta destino = origenPrimero ? segunda : primera;

        if (!grupos.sePuedenVer(origen.getUsuarioId(), destino.getUsuarioId())) {
            throw new CuentaNoEncontradaException(destinoId);
        }

        // Se revisa despues del bloqueo: si llegan dos iguales a la vez, el segundo ya ve al primero.
        Optional<Transferencia> anterior = transferencias.findByOrigenIdAndClaveEnvio(origenId, claveEnvio);
        if (anterior.isPresent()) {
            return comprobarMismoEnvio(anterior.get(), datos);
        }

        // En una emergencia solo se puede enviar el senuelo, con el mismo error de saldo de siempre.
        if (datos.monto().compareTo(emergencia.saldoVisible(origen)) > 0) {
            throw new SaldoInsuficienteException();
        }
        BigDecimal saldoAntes = origen.getSaldo();
        origen.retirar(datos.monto());

        List<Resultado> riesgos = antifraude.evaluar(
                new Envio(origenId, destinoId, datos.monto(), saldoAntes, Instant.now()));
        Instant llegaEn = null;
        EstadoTransferencia estado = EstadoTransferencia.COMPLETADA;
        if (antifraude.debeRetener(riesgos, guardianes.tieneGuardian(origen.getUsuarioId()))) {
            estado = EstadoTransferencia.RETENIDA;
        } else if (espera.debeEsperar(datos.monto())) {
            estado = EstadoTransferencia.EN_ESPERA;
            llegaEn = espera.horaDeLlegada();
        }

        Transferencia envio = transferencias.save(
                new Transferencia(claveEnvio, origen, destino, datos.monto(), datos.concepto(), estado, llegaEn));
        asientos.save(Asiento.salida(origenId, envio.getId(), datos.monto()));
        // Si espera o queda retenida, el dinero ya salio de quien envia, pero todavia no llega.
        if (estado == EstadoTransferencia.COMPLETADA) {
            destino.depositar(datos.monto());
            asientos.save(Asiento.entrada(destinoId, envio.getId(), datos.monto()));
        }
        antifraude.guardar(envio.getId(), riesgos);
        return envio;
    }

    @Transactional(readOnly = true)
    public List<MovimientoResponse> movimientos(UUID cuentaId, int pagina, int tamano) {
        Cuenta cuenta = cuentas.buscar(cuentaId);
        PageRequest cuales = PageRequest.of(pagina, tamano);
        return emergencia.activo(cuenta.getUsuarioId())
                .map(pin -> transferencias.buscarVisiblesEnEmergencia(
                        cuentaId, pin.getEmergenciaDesde(), pin.getMontoSenuelo(), cuales))
                .orElseGet(() -> transferencias.buscarPorCuenta(cuentaId, cuales))
                .stream()
                .map(t -> MovimientoResponse.de(t, cuentaId))
                .toList();
    }

    private Transferencia comprobarMismoEnvio(Transferencia anterior, CrearTransferenciaRequest datos) {
        boolean iguales = anterior.getDestino().getId().equals(datos.cuentaDestinoId())
                && anterior.getMonto().compareTo(datos.monto()) == 0
                && Objects.equals(anterior.getConcepto(), datos.concepto());
        if (!iguales) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Esa clave ya se usó en un envío distinto");
        }
        return anterior;
    }
}