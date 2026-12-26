package com.renzozavala.billeterasegura.cuenta;

import com.renzozavala.billeterasegura.error.CuentaNoEncontradaException;
import com.renzozavala.billeterasegura.libro.Asiento;
import com.renzozavala.billeterasegura.libro.AsientoRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    @Transactional
    public Cuenta crear(String titular) {
        Cuenta cuenta = cuentas.save(new Cuenta(titular.strip(), SALDO_INICIAL));
        asientos.save(Asiento.saldoInicial(cuenta.getId(), SALDO_INICIAL));
        return cuenta;
    }

    @Transactional(readOnly = true)
    public Cuenta buscar(UUID id) {
        return cuentas.findById(id).orElseThrow(() -> new CuentaNoEncontradaException(id));
    }

    /** Busca la cuenta y la bloquea hasta que termine la transferencia. */
    @Transactional
    public Cuenta buscarParaMover(UUID id) {
        return cuentas.buscarYBloquear(id).orElseThrow(() -> new CuentaNoEncontradaException(id));
    }
}