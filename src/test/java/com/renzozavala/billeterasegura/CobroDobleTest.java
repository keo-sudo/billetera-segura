package com.renzozavala.billeterasegura;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.renzozavala.billeterasegura.cuenta.CuentaService;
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
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(properties = "app.espera.monto-minimo=1000000")
@AutoConfigureMockMvc
@Import(PostgresDePrueba.class)
class CobroDobleTest {

    @Autowired
    CuentaService cuentas;

    @Autowired
    TransferenciaService transferencias;

    UUID ana;
    UUID luis;
    UUID clave;

    @BeforeEach
    void preparar() {
        ana = cuentas.crear("Ana").getId();
        luis = cuentas.crear("Luis").getId();
        clave = UUID.randomUUID();
    }

    @Test
    void repetirElEnvioNoCobraDosVeces() {
        UUID primero = enviar("50");
        UUID segundo = enviar("50");

        assertThat(segundo).isEqualTo(primero);
        comprobarSaldoDeAna("950");
    }

    @Test
    void veinteRepeticionesALaVezCobranUnaSola() throws Exception {
        List<Future<UUID>> envios = new ArrayList<>();
        try (var hilos = Executors.newFixedThreadPool(20)) {
            for (int i = 0; i < 20; i++) {
                envios.add(hilos.submit(() -> enviar("50")));
            }
        }

        UUID primero = envios.getFirst().get();
        for (Future<UUID> envio : envios) {
            assertThat(envio.get()).isEqualTo(primero);
        }
        comprobarSaldoDeAna("950");
    }

    @Test
    void rechazaLaMismaClaveConOtroMonto() {
        enviar("50");

        assertThatThrownBy(() -> enviar("80")).isInstanceOf(ResponseStatusException.class);
        comprobarSaldoDeAna("950");
    }

    private UUID enviar(String monto) {
        var datos = new CrearTransferenciaRequest(ana, luis, new BigDecimal(monto), "Prueba");
        return transferencias.transferir(clave, datos).getId();
    }

    private void comprobarSaldoDeAna(String saldo) {
        assertThat(cuentas.buscar(ana).getSaldo()).isEqualByComparingTo(saldo);
    }
}