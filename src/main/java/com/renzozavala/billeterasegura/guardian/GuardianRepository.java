package com.renzozavala.billeterasegura.guardian;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface GuardianRepository extends JpaRepository<Guardian, UUID> {

    List<Guardian> findByGuardianIdOrderByCreadoEn(UUID guardianId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT g FROM Guardian g WHERE g.protegidoId = :protegidoId")
    Optional<Guardian> buscarYBloquear(UUID protegidoId);
}
