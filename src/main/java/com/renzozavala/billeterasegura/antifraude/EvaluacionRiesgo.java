package com.renzozavala.billeterasegura.antifraude;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "evaluaciones_riesgo")
public class EvaluacionRiesgo {

    @Id
    private UUID id;

    @Column(name = "transferencia_id", nullable = false)
    private UUID transferenciaId;

    @Column(nullable = false, length = 20)
    private String origen;

    @Column(nullable = false, length = 20)
    private String version;

    @Column(nullable = false)
    private int puntaje;

    @Column(name = "creada_en", nullable = false)
    private Instant creadaEn;

    @ElementCollection
    @CollectionTable(name = "motivos_riesgo", joinColumns = @JoinColumn(name = "evaluacion_id"))
    @OrderColumn(name = "orden")
    private List<Motivo> motivos = new ArrayList<>();

    protected EvaluacionRiesgo() {
        // Lo necesita JPA
    }

    public EvaluacionRiesgo(UUID transferenciaId, EvaluadorRiesgo.Resultado resultado) {
        this.id = UUID.randomUUID();
        this.transferenciaId = transferenciaId;
        this.origen = resultado.origen();
        this.version = resultado.version();
        this.puntaje = resultado.puntaje();
        this.motivos.addAll(resultado.motivos());
        this.creadaEn = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public UUID getTransferenciaId() {
        return transferenciaId;
    }

    public String getOrigen() {
        return origen;
    }

    public String getVersion() {
        return version;
    }

    public int getPuntaje() {
        return puntaje;
    }

    public List<Motivo> getMotivos() {
        return List.copyOf(motivos);
    }
}
