package com.renzozavala.billeterasegura.pin;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/** Los dos PIN de una persona y, si hay una emergencia, desde cuando y con cuanto dinero senuelo. */
@Entity
@Table(name = "pines")
public class PinDeSeguridad {

    @Id
    @Column(name = "usuario_id")
    private UUID usuarioId;

    @Column(name = "pin_hash", nullable = false, length = 100)
    private String pinHash;

    @Column(name = "emergencia_hash", nullable = false, length = 100)
    private String emergenciaHash;

    @Column(name = "monto_senuelo", nullable = false, precision = 14, scale = 2)
    private BigDecimal montoSenuelo;

    @Column(name = "emergencia_desde")
    private Instant emergenciaDesde;

    @Column(name = "senuelo_inicial", precision = 14, scale = 2)
    private BigDecimal senueloInicial;

    protected PinDeSeguridad() {
        // Lo necesita JPA
    }

    PinDeSeguridad(UUID usuarioId) {
        this.usuarioId = usuarioId;
    }

    void cambiar(String pinHash, String emergenciaHash, BigDecimal montoSenuelo) {
        this.pinHash = pinHash;
        this.emergenciaHash = emergenciaHash;
        this.montoSenuelo = montoSenuelo;
    }

    /** Si la cuenta tiene menos que el senuelo, se muestra lo que tiene. */
    void activarEmergencia(BigDecimal saldoReal) {
        this.senueloInicial = saldoReal.min(montoSenuelo);
        this.emergenciaDesde = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    void terminarEmergencia() {
        this.senueloInicial = null;
        this.emergenciaDesde = null;
    }

    public boolean enEmergencia() {
        return emergenciaDesde != null;
    }

    String getPinHash() {
        return pinHash;
    }

    String getEmergenciaHash() {
        return emergenciaHash;
    }

    public BigDecimal getMontoSenuelo() {
        return montoSenuelo;
    }

    public Instant getEmergenciaDesde() {
        return emergenciaDesde;
    }

    BigDecimal getSenueloInicial() {
        return senueloInicial;
    }
}
