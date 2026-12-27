package com.renzozavala.billeterasegura.transferencia;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TransferenciaRepository extends JpaRepository<Transferencia, UUID> {

    Optional<Transferencia> findByOrigenIdAndClaveEnvio(UUID origenId, UUID claveEnvio);

    // Quien recibe solo ve lo que ya le llego. Quien envia ve todos sus envios.
    // JOIN FETCH trae los titulares en la misma consulta, no en una por cada fila.
    @Query("""
            SELECT t FROM Transferencia t
            JOIN FETCH t.origen
            JOIN FETCH t.destino
            WHERE t.origen.id = :cuentaId
               OR (t.destino.id = :cuentaId
                   AND t.estado = com.renzozavala.billeterasegura.transferencia.EstadoTransferencia.COMPLETADA)
            ORDER BY t.creadaEn DESC, t.id
            """)
    List<Transferencia> buscarPorCuenta(UUID cuentaId, Pageable pagina);
}