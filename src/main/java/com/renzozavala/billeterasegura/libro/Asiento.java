package com.renzozavala.billeterasegura.libro;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/** Una linea del libro: negativa si sale dinero, positiva si entra. */
@Entity
@Table(name = "asientos")
public class Asiento {

    public enum Tipo {
        SALDO_INICIAL,
        SALIDA,
        ENTRADA,
        DEVOLUCION
    }

    @Id
    private UUID id;

    @Column(name = "cuenta_id", nullable = false)
    private UUID cuentaId;

    @Column(name = "transferencia_id")
    private UUID transferenciaId;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal monto;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private Tipo tipo;

    protected Asiento() {
        // Lo necesita JPA
    }

    private Asiento(UUID cuentaId, UUID transferenciaId, BigDecimal monto, Tipo tipo) {
        this.id = UUID.randomUUID();
        this.cuentaId = cuentaId;
        this.transferenciaId = transferenciaId;
        this.monto = monto;
        this.tipo = tipo;
        this.creadoEn = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public static Asiento saldoInicial(UUID cuentaId, BigDecimal monto) {
        return new Asiento(cuentaId, null, monto, Tipo.SALDO_INICIAL);
    }

    public static Asiento salida(UUID cuentaId, UUID transferenciaId, BigDecimal monto) {
        return new Asiento(cuentaId, transferenciaId, monto.negate(), Tipo.SALIDA);
    }

    public static Asiento devolucion(UUID cuentaId, UUID transferenciaId, BigDecimal monto) {
        return new Asiento(cuentaId, transferenciaId, monto, Tipo.DEVOLUCION);
    }

    public static Asiento entrada(UUID cuentaId, UUID transferenciaId, BigDecimal monto) {
        return new Asiento(cuentaId, transferenciaId, monto, Tipo.ENTRADA);
    }
}