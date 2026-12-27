package com.renzozavala.billeterasegura.antifraude;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

public interface EvaluacionRepository extends Repository<EvaluacionRiesgo, UUID> {

    @EntityGraph(attributePaths = "motivos")
    List<EvaluacionRiesgo> findByTransferenciaId(UUID transferenciaId);
}
