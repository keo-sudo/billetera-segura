package com.renzozavala.billeterasegura.comprobante;

import com.renzozavala.billeterasegura.transferencia.EstadoTransferencia;
import com.renzozavala.billeterasegura.transferencia.Transferencia;
import com.renzozavala.billeterasegura.transferencia.TransferenciaRepository;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ComprobanteService {

    public enum Resultado {
        ES_PARA_TI,
        ES_PARA_OTRO,
        FALSO
    }

    /** Si es falso, los demas campos van vacios: no hay ningun dato en el que confiar. */
    public record Verificacion(
            Resultado resultado,
            UUID transferenciaId,
            BigDecimal monto,
            String de,
            String para,
            Instant fecha,
            Instant verificadoAntes) {

        static Verificacion falso() {
            return new Verificacion(Resultado.FALSO, null, null, null, null, null, null);
        }
    }

    private final TransferenciaRepository transferencias;
    private final SelloDeComprobante sello;
    private final JdbcClient jdbc;

    public ComprobanteService(TransferenciaRepository transferencias, SelloDeComprobante sello, JdbcClient jdbc) {
        this.transferencias = transferencias;
        this.sello = sello;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public String crear(UUID transferenciaId, UUID usuarioId) {
        Transferencia envio = transferencias.findById(transferenciaId)
                .filter(t -> usuarioId.equals(t.getOrigen().getUsuarioId())
                        || usuarioId.equals(t.getDestino().getUsuarioId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe ese envío"));
        // Si se firmara antes, alguien podria mostrar el comprobante y despues deshacer el envio.
        if (envio.getEstado() != EstadoTransferencia.COMPLETADA) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El comprobante sale cuando el dinero llega");
        }
        return sello.sellar(datosDe(envio));
    }

    @Transactional
    public Verificacion verificar(String codigo, UUID usuarioId) {
        Optional<Transferencia> encontrado = sello.abrir(codigo).flatMap(this::buscarPago);
        if (encontrado.isEmpty()) {
            return Verificacion.falso();
        }
        Transferencia envio = encontrado.get();
        boolean esParaMi = usuarioId.equals(envio.getDestino().getUsuarioId());
        return new Verificacion(
                esParaMi ? Resultado.ES_PARA_TI : Resultado.ES_PARA_OTRO,
                envio.getId(),
                envio.getMonto(),
                envio.getOrigen().getTitular(),
                envio.getDestino().getTitular(),
                envio.getCreadaEn(),
                esParaMi ? anotarVerificacion(envio.getId()) : null);
    }

    // El sello prueba que lo emitimos nosotros, y la base confirma que el dinero llego.
    private Optional<Transferencia> buscarPago(String datos) {
        try {
            UUID id = UUID.fromString(datos.split("\\|", 2)[0]);
            return transferencias.findById(id)
                    .filter(t -> t.getEstado() == EstadoTransferencia.COMPLETADA)
                    .filter(t -> datosDe(t).equals(datos));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static String datosDe(Transferencia envio) {
        return envio.getId() + "|" + envio.getMonto().toPlainString() + "|" + envio.getCreadaEn().getEpochSecond();
    }

    /** Devuelve cuando se verifico la primera vez, o nada si es la primera. */
    private Instant anotarVerificacion(UUID transferenciaId) {
        int nuevas = jdbc.sql("""
                        INSERT INTO verificaciones (transferencia_id, verificada_en) VALUES (?, now())
                        ON CONFLICT (transferencia_id) DO NOTHING
                        """)
                .param(transferenciaId)
                .update();
        if (nuevas == 1) {
            return null;
        }
        return jdbc.sql("SELECT verificada_en FROM verificaciones WHERE transferencia_id = ?")
                .param(transferenciaId)
                .query(Timestamp.class)
                .single()
                .toInstant();
    }
}
