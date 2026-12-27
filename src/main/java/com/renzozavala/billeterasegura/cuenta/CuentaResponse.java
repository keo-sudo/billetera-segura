package com.renzozavala.billeterasegura.cuenta;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CuentaResponse(UUID id, String titular, BigDecimal saldo, Instant creadaEn) {

    static CuentaResponse de(Cuenta cuenta, BigDecimal saldoVisible) {
        return new CuentaResponse(cuenta.getId(), cuenta.getTitular(), saldoVisible, cuenta.getCreadaEn());
    }
}
