package com.renzozavala.billeterasegura.demo;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Borra las demos vencidas. Tambien al encender, porque el servidor gratuito se apaga cuando nadie entra. */
@Component
public class DemoTarea {

    private static final Logger log = LoggerFactory.getLogger(DemoTarea.class);

    private final DemoService demos;

    public DemoTarea(DemoService demos) {
        this.demos = demos;
    }

    @Scheduled(fixedDelay = 10, timeUnit = TimeUnit.MINUTES)
    public void borrarVencidas() {
        for (UUID id : demos.buscarVencidas()) {
            try {
                demos.borrar(id);
            } catch (RuntimeException e) {
                // Si alguien la esta usando justo ahora, se borra en la siguiente vuelta.
                log.warn("No se pudo borrar la demo {}", id, e);
            }
        }
    }
}
