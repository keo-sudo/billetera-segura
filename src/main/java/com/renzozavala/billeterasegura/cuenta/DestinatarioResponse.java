package com.renzozavala.billeterasegura.cuenta;

import java.util.UUID;

/** Datos para confirmar a quien se envia. No incluye el saldo. */
public record DestinatarioResponse(UUID cuentaId, String nombre) {

    static DestinatarioResponse de(Cuenta cuenta) {
        return new DestinatarioResponse(cuenta.getId(), cuenta.getTitular());
    }
}