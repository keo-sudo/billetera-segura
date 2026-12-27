package com.renzozavala.billeterasegura.proteccion;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Cuenta intentos en memoria. Sirve para una sola copia de la app:
 * con varias copias haria falta un contador compartido.
 */
@Component
public class LimiteDeIntentos {

    private static final int MAXIMO_DE_CLAVES = 50_000;

    private record Ventana(Instant fin, int intentos) {
    }

    private final Map<String, Ventana> ventanas = new ConcurrentHashMap<>();

    /** Suma un intento. Si la clave ya paso su maximo, lo rechaza hasta que termine su tiempo. */
    public void registrar(String clave, int maximo, Duration duracion) {
        Instant ahora = Instant.now();
        borrarVencidas(ahora);

        Ventana actual = ventanas.compute(clave, (k, anterior) -> vencida(anterior, ahora)
                ? new Ventana(ahora.plus(duracion), 1)
                : new Ventana(anterior.fin(), anterior.intentos() + 1));

        if (actual.intentos() > maximo) {
            long minutos = Duration.between(ahora, actual.fin()).toMinutes() + 1;
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Demasiados intentos. Vuelve a probar en " + minutos + " min");
        }
    }

    public void olvidar(String clave) {
        ventanas.remove(clave);
    }

    // Evita que la memoria crezca sin limite si alguien prueba muchisimos correos.
    private void borrarVencidas(Instant ahora) {
        if (ventanas.size() > MAXIMO_DE_CLAVES) {
            ventanas.values().removeIf(ventana -> vencida(ventana, ahora));
        }
    }

    private static boolean vencida(Ventana ventana, Instant ahora) {
        return ventana == null || !ventana.fin().isAfter(ahora);
    }
}