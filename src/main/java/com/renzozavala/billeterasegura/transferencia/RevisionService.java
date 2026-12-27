package com.renzozavala.billeterasegura.transferencia;

import com.renzozavala.billeterasegura.antifraude.EvaluacionRepository;
import com.renzozavala.billeterasegura.antifraude.Motivo;
import com.renzozavala.billeterasegura.antifraude.ReglasAntifraude;
import com.renzozavala.billeterasegura.guardian.GuardianService;
import com.renzozavala.billeterasegura.guardian.GuardianService.Protegido;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Que pasa con los envios que retuvo el antifraude: el guardian decide, o vuelven solos. */
@Service
public class RevisionService {

    public record EnvioPorRevisar(
            UUID id,
            String de,
            String para,
            BigDecimal monto,
            String concepto,
            List<String> motivos,
            boolean esParaMi,
            Instant creadaEn,
            Instant venceEn) {
    }

    // No se usa el detalle del motivo: incluye montos del historial, y el guardian no debe verlos.
    private static final Map<String, String> EXPLICACIONES = Map.of(
            "MONTO_ALTO", "Es un monto alto",
            "MONTO_INUSUAL", "Es mucho más de lo que suele enviar",
            "RAFAGA", "Hizo muchos envíos en pocos minutos",
            "CUENTA_PUENTE", "Varias personas le enviaron dinero a esa cuenta hace poco",
            "VACIA_CUENTA", "Se queda casi sin dinero",
            "DESTINATARIO_NUEVO", "Es la primera vez que le envía");

    private static final int MAXIMO = 50;

    private final TransferenciaRepository transferencias;
    private final EvaluacionRepository evaluaciones;
    private final GuardianService guardianes;
    private final EsperaService espera;
    private final Duration tiempo;

    public RevisionService(
            TransferenciaRepository transferencias,
            EvaluacionRepository evaluaciones,
            GuardianService guardianes,
            EsperaService espera,
            @Value("${app.guardian.tiempo-para-revisar}") Duration tiempo) {
        this.transferencias = transferencias;
        this.evaluaciones = evaluaciones;
        this.guardianes = guardianes;
        this.espera = espera;
        this.tiempo = tiempo;
    }

    @Transactional(readOnly = true)
    public List<EnvioPorRevisar> pendientes(UUID guardianId) {
        List<UUID> protegidos = guardianes.aQuienesCuido(guardianId).stream()
                .map(Protegido::id)
                .filter(id -> guardianes.puedeRevisar(guardianId, id))
                .toList();
        if (protegidos.isEmpty()) {
            return List.of();
        }
        Instant desde = Instant.now().minus(tiempo);
        return transferencias.buscarRetenidasDe(protegidos, desde, PageRequest.of(0, MAXIMO)).stream()
                .map(envio -> new EnvioPorRevisar(
                        envio.getId(),
                        envio.getOrigen().getTitular(),
                        envio.getDestino().getTitular(),
                        envio.getMonto(),
                        envio.getConcepto(),
                        motivos(envio.getId()),
                        guardianId.equals(envio.getDestino().getUsuarioId()),
                        envio.getCreadaEn(),
                        envio.getCreadaEn().plus(tiempo)))
                .toList();
    }

    @Transactional
    public void aprobar(UUID id, UUID guardianId) {
        comprobarQuePuedeRevisar(id, guardianId);
        if (guardianId.equals(transferencias.buscarUsuarioDestino(id).orElse(null))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No puedes aprobar un envío dirigido a ti");
        }
        UUID destinoId = transferencias.buscarDestinoId(id).orElseThrow(EsperaService::noExiste);
        Transferencia envio = bloquearRetenida(id);
        envio.revisar(guardianId);
        espera.entregar(envio, destinoId);
    }

    @Transactional
    public void rechazar(UUID id, UUID guardianId) {
        comprobarQuePuedeRevisar(id, guardianId);
        UUID origenId = transferencias.buscarOrigenId(id).orElseThrow(EsperaService::noExiste);
        Transferencia envio = bloquearRetenida(id);
        envio.revisar(guardianId);
        espera.devolver(envio, origenId, EstadoTransferencia.RECHAZADA);
    }

    /** Nadie respondio a tiempo: el dinero vuelve. Si se resolvio un instante antes, no hace nada. */
    @Transactional
    public void vencer(UUID id) {
        UUID origenId = transferencias.buscarOrigenId(id).orElseThrow(EsperaService::noExiste);
        Transferencia envio = espera.bloquear(id);
        if (envio.getEstado() == EstadoTransferencia.RETENIDA) {
            espera.devolver(envio, origenId, EstadoTransferencia.RECHAZADA);
        }
    }

    @Transactional(readOnly = true)
    public List<UUID> buscarVencidas() {
        return transferencias.buscarRetenidasAntesDe(Instant.now().minus(tiempo), PageRequest.of(0, MAXIMO));
    }

    // Responde igual si el envio no existe o si es de alguien que no cuida.
    private void comprobarQuePuedeRevisar(UUID id, UUID guardianId) {
        UUID protegidoId = transferencias.buscarUsuarioOrigen(id).orElse(null);
        if (!guardianes.puedeRevisar(guardianId, protegidoId)) {
            throw EsperaService.noExiste();
        }
    }

    private Transferencia bloquearRetenida(UUID id) {
        Transferencia envio = espera.bloquear(id);
        boolean aTiempo = envio.getCreadaEn().plus(tiempo).isAfter(Instant.now());
        if (envio.getEstado() != EstadoTransferencia.RETENIDA || !aTiempo) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este envío ya no está en revisión");
        }
        return envio;
    }

    private List<String> motivos(UUID transferenciaId) {
        return evaluaciones.findByTransferenciaId(transferenciaId).stream()
                .filter(evaluacion -> ReglasAntifraude.ORIGEN.equals(evaluacion.getOrigen()))
                .flatMap(evaluacion -> evaluacion.getMotivos().stream())
                .map(Motivo::codigo)
                .map(codigo -> EXPLICACIONES.getOrDefault(codigo, "Se ve distinto a lo normal"))
                .toList();
    }
}
