package com.renzozavala.billeterasegura.cuenta;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface CuentaRepository extends JpaRepository<Cuenta, UUID> {

    Optional<Cuenta> findByUsuarioId(UUID usuarioId);

    boolean existsByUsuarioId(UUID usuarioId);

    boolean existsByIdAndUsuarioId(UUID id, UUID usuarioId);

    @Query("SELECT c FROM Cuenta c JOIN Usuario u ON u.id = c.usuarioId WHERE u.celular = :celular")
    Optional<Cuenta> buscarPorCelular(String celular);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Cuenta c WHERE c.id = :id")
    Optional<Cuenta> buscarYBloquear(UUID id);
}