package com.renzozavala.billeterasegura.transferencia;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** La hora de llegada esta en la base: si la app se apaga, al volver entrega lo pendiente. */
@Component
public class EsperaTarea {

    private static final Logger log = LoggerFactory.getLogger(EsperaTarea.class);
    private static final int MAXIMO_POR_VUELTA = 100;

    private final TransferenciaRepository transferencias;
    private final EsperaService espera;

    public EsperaTarea(TransferenciaRepository transferencias, EsperaService espera) {
        this.transferencias = transferencias;
        this.espera = espera;
    }

    @Scheduled(fixedDelay = 5, timeUnit = TimeUnit.SECONDS)
    public void completarVencidas() {
        for (UUID id : transferencias.buscarVencidas(Instant.now(), PageRequest.of(0, MAXIMO_POR_VUELTA))) {
            try {
                espera.completar(id);
            } catch (RuntimeException e) {
                // Un envio con problemas no debe frenar a los demas.
                log.error("No se pudo completar el envio {}", id, e);
            }
        }
    }
}