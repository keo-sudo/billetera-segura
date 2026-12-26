package com.renzozavala.billeterasegura.transferencia;

import com.renzozavala.billeterasegura.cuenta.Cuenta;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Table(name = "transferencias")
public class Transferencia {

    @Id
    private UUID id;

    @Column(name = "clave_envio", nullable = false)
    private UUID claveEnvio;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuenta_origen_id", nullable = false)
    private Cuenta origen;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuenta_destino_id", nullable = false)
    private Cuenta destino;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal monto;

    @Column(length = 140)
    private String concepto;

    @Column(name = "creada_en", nullable = false)
    private Instant creadaEn;

    protected Transferencia() {
        // Lo necesita JPA
    }

    public Transferencia(UUID claveEnvio, Cuenta origen, Cuenta destino, BigDecimal monto, String concepto) {
        this.id = UUID.randomUUID();
        this.claveEnvio = claveEnvio;
        this.origen = origen;
        this.destino = destino;
        this.monto = monto;
        this.concepto = concepto;
        this.creadaEn = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public UUID getId() {
        return id;
    }

    public UUID getClaveEnvio() {
        return claveEnvio;
    }

    public Cuenta getOrigen() {
        return origen;
    }

    public Cuenta getDestino() {
        return destino;
    }

    public BigDecimal getMonto() {
        return monto;
    }

    public String getConcepto() {
        return concepto;
    }

    public Instant getCreadaEn() {
        return creadaEn;
    }
}