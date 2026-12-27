package com.renzozavala.billeterasegura.cuenta;

import com.renzozavala.billeterasegura.error.CuentaNoEncontradaException;
import com.renzozavala.billeterasegura.libro.Asiento;
import com.renzozavala.billeterasegura.libro.AsientoRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CuentaService {

    /** Dinero ficticio con el que empieza cada cuenta. Lo decide el servidor, no el cliente. */
    static final BigDecimal SALDO_INICIAL = new BigDecimal("1000.00");

    private final CuentaRepository cuentas;
    private final AsientoRepository asientos;

    public CuentaService(CuentaRepository cuentas, AsientoRepository asientos) {
        this.cuentas = cuentas;
        this.asientos = asientos;
    }

    /** Cuenta sin dueno, solo para pruebas y demostraciones. */
    @Transactional
    public Cuenta crear(String titular) {
        return guardar(new Cuenta(null, titular, SALDO_INICIAL));
    }

    @Transactional
    public Cuenta crear(String titular, UUID usuarioId) {
        if (cuentas.existsByUsuarioId(usuarioId)) {
            throw cuentaRepetida();
        }
        try {
            return guardar(new Cuenta(usuarioId, titular, SALDO_INICIAL));
        } catch (DataIntegrityViolationException e) {
            // Dos pedidos a la vez: la base solo acepta una cuenta por usuario.
            throw cuentaRepetida();
        }
    }

    @Transactional(readOnly = true)
    public Cuenta buscar(UUID id) {
        return cuentas.findById(id).orElseThrow(() -> new CuentaNoEncontradaException(id));
    }

    @Transactional(readOnly = true)
    public Cuenta buscarDeUsuario(UUID usuarioId) {
        return cuentas.findByUsuarioId(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Todavía no tienes una cuenta"));
    }

    @Transactional(readOnly = true)
    public Cuenta buscarPorCelular(String celular) {
        return cuentas.buscarPorCelular(celular)
                .orElseThrow(CuentaService::celularSinCuenta);
    }

    /** Si la cuenta es de otro responde igual que si no existiera, para no dar pistas. */
    @Transactional(readOnly = true)
    public void comprobarDueno(UUID cuentaId, UUID usuarioId) {
        if (!cuentas.existsByIdAndUsuarioId(cuentaId, usuarioId)) {
            throw new CuentaNoEncontradaException(cuentaId);
        }
    }

    /** Busca la cuenta y la bloquea hasta que termine la transferencia. */
    @Transactional
    public Cuenta buscarParaMover(UUID id) {
        return cuentas.buscarYBloquear(id).orElseThrow(() -> new CuentaNoEncontradaException(id));
    }

    private Cuenta guardar(Cuenta nueva) {
        Cuenta cuenta = cuentas.saveAndFlush(nueva);
        asientos.save(Asiento.saldoInicial(cuenta.getId(), SALDO_INICIAL));
        return cuenta;
    }

    static ResponseStatusException celularSinCuenta() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No hay ninguna cuenta con ese celular");
    }

    private static ResponseStatusException cuentaRepetida() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Ya tienes una cuenta");
    }
}