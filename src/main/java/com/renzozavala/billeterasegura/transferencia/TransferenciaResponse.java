package com.renzozavala.billeterasegura.transferencia;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransferenciaResponse(
        UUID id,
        UUID cuentaOrigenId,
        UUID cuentaDestinoId,
        BigDecimal monto,
        String concepto,
        EstadoTransferencia estado,
        Instant llegaEn,
        Instant creadaEn) {

    static TransferenciaResponse de(Transferencia t) {
        return new TransferenciaResponse(
                t.getId(),
                t.getOrigen().getId(),
                t.getDestino().getId(),
                t.getMonto(),
                t.getConcepto(),
                t.getEstado(),
                t.getLlegaEn(),
                t.getCreadaEn());
    }
}
