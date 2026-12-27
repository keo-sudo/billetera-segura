package com.renzozavala.billeterasegura.guardian;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/** Una persona de confianza que revisa los envios sospechosos de otra. */
@Entity
@Table(name = "guardianes")
public class Guardian {

    @Id
    @Column(name = "protegido_id")
    private UUID protegidoId;

    @Column(name = "guardian_id", nullable = false)
    private UUID guardianId;

    @Column(nullable = false)
    private boolean aceptado;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(name = "termina_en")
    private Instant terminaEn;

    protected Guardian() {
        // Lo necesita JPA
    }

    Guardian(UUID protegidoId) {
        this.protegidoId = protegidoId;
    }

    void invitar(UUID nuevoGuardianId) {
        this.guardianId = nuevoGuardianId;
        this.aceptado = false;
        this.terminaEn = null;
        this.creadoEn = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    void aceptar() {
        this.aceptado = true;
    }

    void terminar(Instant cuando) {
        // Pedirlo otra vez no reinicia la espera.
        if (terminaEn == null) {
            this.terminaEn = cuando.truncatedTo(ChronoUnit.MICROS);
        }
    }

    void conservar() {
        this.terminaEn = null;
    }

    public boolean terminado() {
        return terminaEn != null && !terminaEn.isAfter(Instant.now());
    }

    public boolean cuida() {
        return aceptado && !terminado();
    }

    public UUID getProtegidoId() {
        return protegidoId;
    }

    public UUID getGuardianId() {
        return guardianId;
    }

    public boolean isAceptado() {
        return aceptado;
    }

    public Instant getTerminaEn() {
        return terminaEn;
    }
}
