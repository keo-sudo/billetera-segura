package com.renzozavala.billeterasegura;

import static org.assertj.core.api.Assertions.assertThat;

import com.renzozavala.billeterasegura.cuenta.CuentaService;
import com.renzozavala.billeterasegura.error.SaldoInsuficienteException;
import com.renzozavala.billeterasegura.transferencia.CrearTransferenciaRequest;
import com.renzozavala.billeterasegura.transferencia.TransferenciaService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

// Sin retenciones ni esperas: aqui se prueban solo las transferencias.
@SpringBootTest(properties = {"app.antifraude.umbral=101", "app.espera.monto-minimo=1000000"})
@AutoConfigureMockMvc
@Import(PostgresDePrueba.class)
class ConcurrenciaTest {

    @Autowired
    CuentaService cuentas;

    @Autowired
    TransferenciaService transferencias;

    UUID ana;
    UUID luis;

    @BeforeEach
    void crearCuentas() {
        ana = cuentas.crear("Ana").getId();
        luis = cuentas.crear("Luis").getId();
    }

    @Test
    void veinteEnviosALaVezNoGastanMasDelSaldo() throws Exception {
        List<Future<Boolean>> envios = new ArrayList<>();
        try (var hilos = Executors.newFixedThreadPool(20)) {
            for (int i = 0; i < 20; i++) {
                envios.add(hilos.submit(() -> enviar(ana, luis, "100")));
            }
        }

        // Ana tiene 1000: solo alcanzan 10 envios de 100
        assertThat(contarAceptados(envios)).isEqualTo(10);
        comprobarSaldos("0", "2000");
    }

    @Test
    void losEnviosCruzadosNoSeTraban() throws Exception {
        List<Future<Boolean>> envios = new ArrayList<>();
        try (var hilos = Executors.newFixedThreadPool(20)) {
            for (int i = 0; i < 50; i++) {
                envios.add(hilos.submit(() -> enviar(ana, luis, "1")));
                envios.add(hilos.submit(() -> enviar(luis, ana, "1")));
            }
        }

        assertThat(contarAceptados(envios)).isEqualTo(100);
        comprobarSaldos("1000", "1000");
    }

    private boolean enviar(UUID origen, UUID destino, String monto) {
        try {
                        transferencias.transferir(UUID.randomUUID(), new CrearTransferenciaRequest(origen, destino, new BigDecimal(monto), "Prueba"));
            return true;
        } catch (SaldoInsuficienteException e) {
            return false;
        }
    }

    private int contarAceptados(List<Future<Boolean>> envios) throws Exception {
        int aceptados = 0;
        for (Future<Boolean> envio : envios) {
            if (envio.get()) {
                aceptados++;
            }
        }
        return aceptados;
    }

    private void comprobarSaldos(String saldoAna, String saldoLuis) {
        assertThat(cuentas.buscar(ana).getSaldo()).isEqualByComparingTo(saldoAna);
        assertThat(cuentas.buscar(luis).getSaldo()).isEqualByComparingTo(saldoLuis);
    }
}