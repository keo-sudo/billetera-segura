package com.renzozavala.billeterasegura.cuenta;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CrearCuentaRequest(
        @NotBlank(message = "El titular es obligatorio")
        @Size(max = 100, message = "El titular admite hasta 100 caracteres")
        String titular) {
}
