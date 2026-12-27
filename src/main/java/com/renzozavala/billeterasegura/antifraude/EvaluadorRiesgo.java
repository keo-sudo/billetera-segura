package com.renzozavala.billeterasegura.antifraude;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Todo evaluador recibe un envio y devuelve un puntaje con sus motivos. Ninguno decide por si mismo. */
public interface EvaluadorRiesgo {

    record Envio(UUID origenId, UUID destinoId, BigDecimal monto, BigDecimal saldoAntes, Instant momento) {
    }

    record Resultado(String origen, String version, int puntaje, List<Motivo> motivos) {
    }

    Resultado evaluar(Envio envio);
}
