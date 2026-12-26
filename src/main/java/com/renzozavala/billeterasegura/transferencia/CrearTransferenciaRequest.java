package com.renzozavala.billeterasegura.transferencia;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

public record CrearTransferenciaRequest(
        @NotNull(message = "La cuenta de origen es obligatoria")
        UUID cuentaOrigenId,

        @NotNull(message = "La cuenta de destino es obligatoria")
        UUID cuentaDestinoId,

        @NotNull(message = "El monto es obligatorio")
        @Positive(message = "El monto debe ser mayor que cero")
        @Digits(integer = 12, fraction = 2, message = "El monto admite hasta 2 decimales")
        BigDecimal monto,

        @Size(max = 140, message = "El concepto admite hasta 140 caracteres")
        String concepto) {
}
