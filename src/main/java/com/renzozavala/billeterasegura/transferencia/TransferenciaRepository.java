package com.renzozavala.billeterasegura.transferencia;

import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface TransferenciaRepository extends JpaRepository<Transferencia, UUID> {

    Optional<Transferencia> findByOrigenIdAndClaveEnvio(UUID origenId, UUID claveEnvio);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Transferencia t WHERE t.id = :id")
    Optional<Transferencia> buscarYBloquear(UUID id);

    // Solo traen el id: asi la cuenta se lee recien al bloquearla, con su saldo actual.
    @Query("SELECT t.origen.id FROM Transferencia t WHERE t.id = :id")
    Optional<UUID> buscarOrigenId(UUID id);

    @Query("SELECT t.destino.id FROM Transferencia t WHERE t.id = :id")
    Optional<UUID> buscarDestinoId(UUID id);

    @Query("""
            SELECT t.id FROM Transferencia t
            WHERE t.estado = com.renzozavala.billeterasegura.transferencia.EstadoTransferencia.EN_ESPERA
              AND t.llegaEn <= :ahora
            ORDER BY t.llegaEn
            """)
    List<UUID> buscarVencidas(Instant ahora, Pageable pagina);

    // Quien recibe solo ve lo que ya le llego o esta en camino. Quien envia ve todos sus envios.
    // JOIN FETCH trae los titulares en la misma consulta, no en una por cada fila.
    @Query("""
            SELECT t FROM Transferencia t
            JOIN FETCH t.origen
            JOIN FETCH t.destino
            WHERE t.origen.id = :cuentaId
               OR (t.destino.id = :cuentaId
                   AND t.estado IN (
                       com.renzozavala.billeterasegura.transferencia.EstadoTransferencia.COMPLETADA,
                       com.renzozavala.billeterasegura.transferencia.EstadoTransferencia.EN_ESPERA))
            ORDER BY t.creadaEn DESC, t.id
            """)
    List<Transferencia> buscarPorCuenta(UUID cuentaId, Pageable pagina);

    // Igual que la anterior, pero sin los montos grandes que delatarian el saldo real.
    @Query("""
            SELECT t FROM Transferencia t
            JOIN FETCH t.origen
            JOIN FETCH t.destino
            WHERE (t.origen.id = :cuentaId
               OR (t.destino.id = :cuentaId
                   AND t.estado IN (
                       com.renzozavala.billeterasegura.transferencia.EstadoTransferencia.COMPLETADA,
                       com.renzozavala.billeterasegura.transferencia.EstadoTransferencia.EN_ESPERA)))
              AND (t.monto <= :tope OR (t.origen.id = :cuentaId AND t.creadaEn >= :desde))
            ORDER BY t.creadaEn DESC, t.id
            """)
    List<Transferencia> buscarVisiblesEnEmergencia(
            UUID cuentaId, Instant desde, BigDecimal tope, Pageable pagina);
}