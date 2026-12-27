package com.renzozavala.billeterasegura.transferencia;

import com.renzozavala.billeterasegura.cuenta.Cuenta;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Una transferencia vista desde una de las dos cuentas. */
public record MovimientoResponse(
        UUID transferenciaId,
        Tipo tipo,
        String contraparte,
        BigDecimal monto,
        String concepto,
        EstadoTransferencia estado,
        Instant llegaEn,
        Instant fecha) {

    public enum Tipo {
        ENVIADA,
        RECIBIDA
    }

    static MovimientoResponse de(Transferencia t, UUID cuentaId) {
        boolean enviada = t.getOrigen().getId().equals(cuentaId);
        Cuenta contraparte = enviada ? t.getDestino() : t.getOrigen();
        return new MovimientoResponse(
                t.getId(),
                enviada ? Tipo.ENVIADA : Tipo.RECIBIDA,
                contraparte.getTitular(),
                t.getMonto(),
                t.getConcepto(),
                t.getEstado(),
                t.getLlegaEn(),
                t.getCreadaEn());
    }
}
