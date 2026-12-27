package com.renzozavala.billeterasegura.transferencia;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface ContactoRepository extends Repository<Transferencia, UUID> {

    // Solo personas a las que ya envie: su celular ya lo conozco.
    @Query("""
            SELECT new com.renzozavala.billeterasegura.transferencia.ContactoResponse(u.celular, u.nombre)
            FROM Transferencia t
            JOIN t.destino d
            JOIN Usuario u ON u.id = d.usuarioId
            WHERE t.origen.id = :cuentaId AND u.celular IS NOT NULL
              AND t.estado = com.renzozavala.billeterasegura.transferencia.EstadoTransferencia.COMPLETADA
            GROUP BY u.celular, u.nombre
            ORDER BY MAX(t.creadaEn) DESC
            """)
    List<ContactoResponse> recientes(UUID cuentaId, Pageable pagina);
}