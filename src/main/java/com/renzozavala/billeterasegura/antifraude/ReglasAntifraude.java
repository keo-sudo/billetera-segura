package com.renzozavala.billeterasegura.antifraude;

import com.renzozavala.billeterasegura.transferencia.EstadoTransferencia;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.stereotype.Component;

@Component
public class ReglasAntifraude implements EvaluadorRiesgo {

    public static final String ORIGEN = "REGLAS";
    private static final String VERSION = "v1";

    private static final BigDecimal MONTO_ALTO = new BigDecimal("500");
    private static final BigDecimal VECES_INUSUAL = new BigDecimal("5");
    private static final int ENVIOS_PARA_PROMEDIO = 3;
    private static final int ENVIOS_RAFAGA = 5;
    private static final Duration TIEMPO_RAFAGA = Duration.ofMinutes(10);
    private static final int PERSONAS_PUENTE = 3;
    private static final Duration TIEMPO_PUENTE = Duration.ofHours(1);
    private static final BigDecimal RESTO_MINIMO = new BigDecimal("0.10");
    private static final BigDecimal MONTO_PARA_VACIAR = new BigDecimal("100");

    private final HistorialRepository historial;
    private final List<Function<Envio, Optional<Motivo>>> reglas = List.of(
            this::montoAlto,
            this::montoInusual,
            this::rafaga,
            this::cuentaPuente,
            this::vaciaLaCuenta,
            this::destinatarioNuevo);

    public ReglasAntifraude(HistorialRepository historial) {
        this.historial = historial;
    }

    @Override
    public Resultado evaluar(Envio envio) {
        List<Motivo> motivos = reglas.stream()
                .map(regla -> regla.apply(envio))
                .flatMap(Optional::stream)
                .toList();
        int suma = motivos.stream().mapToInt(Motivo::puntos).sum();
        return new Resultado(ORIGEN, VERSION, Math.min(suma, 100), motivos);
    }

    private Optional<Motivo> montoAlto(Envio envio) {
        if (envio.monto().compareTo(MONTO_ALTO) < 0) {
            return Optional.empty();
        }
        return motivo("MONTO_ALTO", 30, "El monto es de " + soles(envio.monto()));
    }

    private Optional<Motivo> montoInusual(Envio envio) {
        // Con pocos envios el promedio todavia no dice nada.
        if (historial.countByOrigenIdAndEstado(envio.origenId(), EstadoTransferencia.COMPLETADA)
                < ENVIOS_PARA_PROMEDIO) {
            return Optional.empty();
        }
        BigDecimal promedio = BigDecimal.valueOf(
                historial.promedioEnviado(envio.origenId(), EstadoTransferencia.COMPLETADA));
        if (envio.monto().compareTo(promedio.multiply(VECES_INUSUAL)) < 0) {
            return Optional.empty();
        }
        BigDecimal veces = envio.monto().divide(promedio, 0, RoundingMode.DOWN);
        return motivo("MONTO_INUSUAL", 40, "Es " + veces + " veces su envío promedio de " + soles(promedio));
    }

    private Optional<Motivo> rafaga(Envio envio) {
        long recientes = historial.countByOrigenIdAndCreadaEnAfter(
                envio.origenId(), envio.momento().minus(TIEMPO_RAFAGA));
        if (recientes < ENVIOS_RAFAGA) {
            return Optional.empty();
        }
        return motivo("RAFAGA", 40, "Ya hizo " + recientes + " envíos en los últimos 10 minutos");
    }

    private Optional<Motivo> cuentaPuente(Envio envio) {
        long personas = historial.personasQueEnviaronA(
                envio.destinoId(), envio.momento().minus(TIEMPO_PUENTE));
        if (personas < PERSONAS_PUENTE) {
            return Optional.empty();
        }
        return motivo("CUENTA_PUENTE", 35, "El destino recibió envíos de " + personas + " personas en la última hora");
    }

    private Optional<Motivo> vaciaLaCuenta(Envio envio) {
        BigDecimal queda = envio.saldoAntes().subtract(envio.monto());
        boolean dejaPoco = queda.compareTo(envio.saldoAntes().multiply(RESTO_MINIMO)) < 0;
        if (envio.monto().compareTo(MONTO_PARA_VACIAR) < 0 || !dejaPoco) {
            return Optional.empty();
        }
        return motivo("VACIA_CUENTA", 25, "Deja solo " + soles(queda) + " de " + soles(envio.saldoAntes()));
    }

    private Optional<Motivo> destinatarioNuevo(Envio envio) {
        if (historial.existsByOrigenIdAndDestinoIdAndEstado(
                envio.origenId(), envio.destinoId(), EstadoTransferencia.COMPLETADA)) {
            return Optional.empty();
        }
        return motivo("DESTINATARIO_NUEVO", 20, "Es la primera vez que le envía a esta persona");
    }

    private static Optional<Motivo> motivo(String codigo, int puntos, String detalle) {
        return Optional.of(new Motivo(codigo, puntos, detalle));
    }

    private static String soles(BigDecimal monto) {
        return "S/ " + monto.setScale(2, RoundingMode.HALF_UP);
    }
}
