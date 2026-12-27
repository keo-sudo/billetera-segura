package com.renzozavala.billeterasegura.transferencia;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Devuelve el dinero de los envios retenidos que nadie reviso a tiempo. */
@Component
public class RevisionTarea {

    private static final Logger log = LoggerFactory.getLogger(RevisionTarea.class);

    private final RevisionService revision;

    public RevisionTarea(RevisionService revision) {
        this.revision = revision;
    }

    @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.MINUTES)
    public void devolverSinRespuesta() {
        for (UUID id : revision.buscarVencidas()) {
            try {
                revision.vencer(id);
            } catch (RuntimeException e) {
                // Un envio con problemas no debe frenar a los demas.
                log.error("No se pudo devolver el envio {}", id, e);
            }
        }
    }
}
