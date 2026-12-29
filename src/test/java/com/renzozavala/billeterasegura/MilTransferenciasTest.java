package com.renzozavala.billeterasegura;

import static org.assertj.core.api.Assertions.assertThat;

import com.renzozavala.billeterasegura.cuenta.CuentaService;
import com.renzozavala.billeterasegura.transferencia.CrearTransferenciaRequest;
import com.renzozavala.billeterasegura.transferencia.TransferenciaService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Lanza 1000 envios a la vez, 200 de ellos repetidos, contra dos codigos: uno ingenuo y el de la billetera.
 * Para ver la comparacion: mvnw.cmd test -Dtest=MilTransferenciasTest
 */
// Sin retenciones ni esperas, para que todo el dinero llegue y se pueda contar.
@SpringBootTest(properties = {
        "app.antifraude.umbral=101",
        "app.espera.monto-minimo=1000000",
        // 30 envios se atienden al mismo tiempo; los demas hacen cola hasta que se libera una conexion.
        "spring.datasource.hikari.maximum-pool-size=30",
        "spring.datasource.hikari.connection-timeout=120000"
})
@Import(PostgresDePrueba.class)
class MilTransferenciasTest {

    private static final int CUENTAS = 20;
    private static final int ENVIOS = 1000;
    private static final int REPETIDOS = 200;
    private static final BigDecimal SALDO_INICIAL = new BigDecimal("1000.00");
    private static final BigDecimal TOTAL = SALDO_INICIAL.multiply(BigDecimal.valueOf(CUENTAS));

    /** Guarda posiciones y no ids, para que los dos codigos reciban exactamente la misma carga. */
    private record Pedido(UUID clave, int origen, int destino, BigDecimal monto) {
    }

    private record Resultado(BigDecimal total, int cuentasMal, int cobrosDeMas, int fallidos, double segundos) {
    }

    /** Devuelve el id del cobro. Si un envio repetido devuelve el mismo id, no se cobro otra vez. */
    @FunctionalInterface
    private interface Codigo {
        UUID enviar(UUID origen, UUID destino, Pedido pedido);
    }

    @Autowired
    CuentaService cuentas;

    @Autowired
    TransferenciaService transferencias;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    TransactionTemplate transaccion;

    @Test
    void milEnviosALaVezNoPierdenNiUnCentimo() throws Exception {
        List<Pedido> pedidos = prepararPedidos();
        CodigoIngenuo ingenuo = new CodigoIngenuo(jdbc, transaccion);

        Resultado malo = lanzar("Ingenuo", pedidos, (origen, destino, p) -> ingenuo.transferir(origen, destino, p.monto()));
        borrarCuentasDanadas();
        Resultado bueno = lanzar("Billetera", pedidos, (origen, destino, p) -> transferencias.transferir(
                p.clave(), new CrearTransferenciaRequest(origen, destino, p.monto(), "Carga")).getId());
        mostrar(malo, bueno);

        assertThat(bueno.total()).isEqualByComparingTo(TOTAL);
        assertThat(bueno.cuentasMal()).isZero();
        assertThat(bueno.cobrosDeMas()).isZero();
        assertThat(bueno.fallidos()).isZero();
    }

    /** Montos de S/ 1.00 a S/ 15.99. La semilla fija repite la misma carga en cada prueba. */
    private static List<Pedido> prepararPedidos() {
        Random azar = new Random(2026);
        List<Pedido> pedidos = new ArrayList<>();
        for (int i = 0; i < ENVIOS; i++) {
            int origen = azar.nextInt(CUENTAS);
            int destino = (origen + azar.nextInt(1, CUENTAS)) % CUENTAS;
            pedidos.add(new Pedido(UUID.randomUUID(), origen, destino, BigDecimal.valueOf(azar.nextInt(100, 1600), 2)));
        }
        // Como cuando se corta el internet y alguien toca Enviar otra vez: llega la misma clave.
        pedidos.addAll(List.copyOf(pedidos.subList(0, REPETIDOS)));
        Collections.shuffle(pedidos, azar);
        return pedidos;
    }

    private Resultado lanzar(String nombre, List<Pedido> pedidos, Codigo codigo) throws Exception {
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < CUENTAS; i++) {
            ids.add(cuentas.crear(nombre + " " + i).getId());
        }

        // Todos esperan en la linea de salida y arrancan juntos.
        CountDownLatch salida = new CountDownLatch(1);
        List<Future<UUID>> respuestas = new ArrayList<>();
        long inicio;
        try (var hilos = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Pedido p : pedidos) {
                respuestas.add(hilos.submit(() -> {
                    salida.await();
                    return codigo.enviar(ids.get(p.origen()), ids.get(p.destino()), p);
                }));
            }
            inicio = System.nanoTime();
            salida.countDown();
        }
        double segundos = (System.nanoTime() - inicio) / 1e9;
        return revisar(pedidos, respuestas, ids, segundos);
    }

    /** LibroTest compara cada saldo con su libro, y estas cuentas ya no coinciden. */
    private void borrarCuentasDanadas() {
        jdbc.sql("DELETE FROM asientos WHERE cuenta_id IN (SELECT id FROM cuentas WHERE titular LIKE 'Ingenuo %')").update();
        jdbc.sql("DELETE FROM cuentas WHERE titular LIKE 'Ingenuo %'").update();
    }

    /** Rehace las cuentas a mano, cobrando cada envio una sola vez, y las compara con la base. */
    private Resultado revisar(List<Pedido> pedidos, List<Future<UUID>> respuestas, List<UUID> ids, double segundos) {
        List<BigDecimal> esperado = new ArrayList<>(Collections.nCopies(CUENTAS, SALDO_INICIAL));
        Set<UUID> envios = new HashSet<>();
        Set<UUID> cobros = new HashSet<>();
        int fallidos = 0;
        for (int i = 0; i < pedidos.size(); i++) {
            if (respuestas.get(i).state() != Future.State.SUCCESS) {
                fallidos++;
                continue;
            }
            Pedido p = pedidos.get(i);
            cobros.add(respuestas.get(i).resultNow());
            if (envios.add(p.clave())) {
                esperado.set(p.origen(), esperado.get(p.origen()).subtract(p.monto()));
                esperado.set(p.destino(), esperado.get(p.destino()).add(p.monto()));
            }
        }

        BigDecimal total = BigDecimal.ZERO;
        int cuentasMal = 0;
        for (int i = 0; i < CUENTAS; i++) {
            BigDecimal saldo = cuentas.buscar(ids.get(i)).getSaldo();
            total = total.add(saldo);
            if (saldo.compareTo(esperado.get(i)) != 0) {
                cuentasMal++;
            }
        }
        return new Resultado(total, cuentasMal, cobros.size() - envios.size(), fallidos, segundos);
    }

    // Sin tildes: la ventana de CMD las muestra mal.
    private static void mostrar(Resultado malo, Resultado bueno) {
        String linea = "  " + "-".repeat(66);
        System.out.println();
        System.out.printf("  %d ENVIOS A LA VEZ + %d REPETIDOS, ENTRE %d CUENTAS%n", ENVIOS, REPETIDOS, CUENTAS);
        System.out.println(linea);
        fila("", "Codigo ingenuo", "BilleteraSegura");
        System.out.println(linea);
        fila("Dinero al empezar", soles(TOTAL), soles(TOTAL));
        fila("Dinero al terminar", soles(malo.total()), soles(bueno.total()));
        fila("Descuadre", soles(malo.total().subtract(TOTAL)), soles(bueno.total().subtract(TOTAL)));
        fila("Cuentas con saldo malo", malo.cuentasMal() + " de " + CUENTAS, bueno.cuentasMal() + " de " + CUENTAS);
        fila("Envios cobrados dos veces", malo.cobrosDeMas(), bueno.cobrosDeMas());
        fila("Envios que fallaron", malo.fallidos(), bueno.fallidos());
        fila("Tiempo", segundos(malo), segundos(bueno));
        System.out.println(linea);
        System.out.println();
    }

    private static void fila(String dato, Object malo, Object bueno) {
        System.out.printf("  %-28s%19s%19s%n", dato, malo, bueno);
    }

    private static String soles(BigDecimal monto) {
        return "S/ " + String.format(Locale.US, "%,.2f", monto);
    }

    private static String segundos(Resultado resultado) {
        return String.format(Locale.US, "%.1f s", resultado.segundos());
    }
}
