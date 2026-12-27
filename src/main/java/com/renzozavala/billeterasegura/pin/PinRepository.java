package com.renzozavala.billeterasegura.pin;

import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface PinRepository extends JpaRepository<PinDeSeguridad, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PinDeSeguridad p WHERE p.usuarioId = :usuarioId")
    Optional<PinDeSeguridad> buscarYBloquear(UUID usuarioId);

    // Solo trae el id: asi la cuenta se lee recien al bloquearla, con su saldo actual.
    @Query("SELECT c.id FROM Cuenta c WHERE c.usuarioId = :usuarioId")
    Optional<UUID> buscarCuentaId(UUID usuarioId);

    /** Suma del libro desde la emergencia, contando solo los movimientos que se muestran. */
    @Query("""
            SELECT SUM(a.monto) FROM Asiento a
            JOIN Transferencia t ON t.id = a.transferenciaId
            WHERE a.cuentaId = :cuentaId
              AND a.creadoEn >= :desde
              AND (t.monto <= :tope OR (t.origen.id = :cuentaId AND t.creadaEn >= :desde))
            """)
    Optional<BigDecimal> sumarVisibles(UUID cuentaId, Instant desde, BigDecimal tope);
}
