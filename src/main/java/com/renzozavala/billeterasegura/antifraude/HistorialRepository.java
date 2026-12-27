package com.renzozavala.billeterasegura.antifraude;

import com.renzozavala.billeterasegura.transferencia.EstadoTransferencia;
import com.renzozavala.billeterasegura.transferencia.Transferencia;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface HistorialRepository extends Repository<Transferencia, UUID> {

    long countByOrigenIdAndEstado(UUID origenId, EstadoTransferencia estado);

    long countByOrigenIdAndCreadaEnAfter(UUID origenId, Instant desde);

    boolean existsByOrigenIdAndDestinoIdAndEstado(UUID origenId, UUID destinoId, EstadoTransferencia estado);

    @Query("SELECT AVG(t.monto) FROM Transferencia t WHERE t.origen.id = :origenId AND t.estado = :estado")
    Double promedioEnviado(UUID origenId, EstadoTransferencia estado);

    @Query("""
            SELECT COUNT(DISTINCT t.origen.id) FROM Transferencia t
            WHERE t.destino.id = :destinoId AND t.creadaEn > :desde
            """)
    long personasQueEnviaronA(UUID destinoId, Instant desde);
}
