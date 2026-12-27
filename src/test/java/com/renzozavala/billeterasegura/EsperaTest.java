package com.renzozavala.billeterasegura;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.renzozavala.billeterasegura.cuenta.CuentaService;
import com.renzozavala.billeterasegura.transferencia.CrearTransferenciaRequest;
import com.renzozavala.billeterasegura.transferencia.EsperaService;
import com.renzozavala.billeterasegura.transferencia.EsperaTarea;
import com.renzozavala.billeterasegura.transferencia.EstadoTransferencia;
import com.renzozavala.billeterasegura.transferencia.Transferencia;
import com.renzozavala.billeterasegura.transferencia.TransferenciaService;
import com.renzozavala.billeterasegura.usuario.AuthService;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresDePrueba.class)
class EsperaTest {

    @Autowired
    CuentaService cuentas;

    @Autowired
    AuthService usuarios;

    @Autowired
    TransferenciaService transferencias;

    @Autowired
    EsperaService espera;

    @Autowired
    EsperaTarea tarea;

    @Autowired
    JdbcTemplate jdbc;

    UUID usuarioAna;
    UUID usuarioLuis;
    UUID ana;
    UUID luis;

    @BeforeEach
    void crearCuentas() {
        usuarioAna = registrar("Ana");
        usuarioLuis = registrar("Luis");
        ana = cuentas.crear("Ana", usuarioAna).getId();
        luis = cuentas.crear("Luis", usuarioLuis).getId();
    }

    @Test
    void unEnvioEsperaYLuegoLlegaSolo() {
        Transferencia envio = enviar("200");

        assertThat(envio.getEstado()).isEqualTo(EstadoTransferencia.EN_ESPERA);
        comprobarSaldos("800", "1000");

        jdbc.update("UPDATE transferencias SET llega_en = now() - interval '1 second' WHERE id = ?", envio.getId());
        tarea.completarVencidas();

        comprobarSaldos("800", "1200");
    }

    @Test
    void soloEsperaLaPrimeraVezSinImportarElMonto() {
        Transferencia primero = enviar("0.50");
        assertThat(primero.getEstado()).isEqualTo(EstadoTransferencia.EN_ESPERA);

        espera.entregarYa(primero.getId(), usuarioAna);
        assertThat(enviar("200").getEstado()).isEqualTo(EstadoTransferencia.COMPLETADA);
    }

    @Test
    void deshacerDevuelveElDineroUnaSolaVez() {
        UUID envio = enviar("200").getId();

        assertThat(espera.deshacer(envio, usuarioAna).getEstado()).isEqualTo(EstadoTransferencia.DESHECHA);
        assertThatThrownBy(() -> espera.deshacer(envio, usuarioAna)).isInstanceOf(ResponseStatusException.class);
        espera.completar(envio);

        comprobarSaldos("1000", "1000");
    }

    @Test
    void entregarYaNoEsperaYLuegoNoSePuedeDeshacer() {
        UUID envio = enviar("200").getId();

        assertThatThrownBy(() -> espera.entregarYa(envio, usuarioLuis)).isInstanceOf(ResponseStatusException.class);
        assertThat(espera.entregarYa(envio, usuarioAna).getEstado()).isEqualTo(EstadoTransferencia.COMPLETADA);
        espera.entregarYa(envio, usuarioAna);
        assertThatThrownBy(() -> espera.deshacer(envio, usuarioAna)).isInstanceOf(ResponseStatusException.class);

        comprobarSaldos("800", "1200");
    }

    @Test
    void soloQuienEnvioPuedeDeshacer() {
        UUID envio = enviar("200").getId();

        assertThatThrownBy(() -> espera.deshacer(envio, usuarioLuis)).isInstanceOf(ResponseStatusException.class);
        comprobarSaldos("800", "1000");
    }

    @Test
    void deshacerYCompletarALaVezNoCreaNiPierdeDinero() throws Exception {
        for (int vuelta = 0; vuelta < 10; vuelta++) {
            crearCuentas();
            UUID envio = enviar("200").getId();
            CountDownLatch salida = new CountDownLatch(1);

            try (var hilos = Executors.newFixedThreadPool(2)) {
                hilos.submit(() -> {
                    salida.await();
                    espera.completar(envio);
                    return null;
                });
                hilos.submit(() -> {
                    salida.await();
                    return espera.deshacer(envio, usuarioAna);
                });
                salida.countDown();
            }

            BigDecimal total = cuentas.buscar(ana).getSaldo().add(cuentas.buscar(luis).getSaldo());
            assertThat(total).isEqualByComparingTo("2000");
        }
    }

    private Transferencia enviar(String monto) {
        return transferencias.transferir(
                UUID.randomUUID(), new CrearTransferenciaRequest(ana, luis, new BigDecimal(monto), "Prueba"));
    }

    private UUID registrar(String nombre) {
        return usuarios.registrar(
                        nombre, UUID.randomUUID() + "@example.com", DatosDePrueba.celular(), "una-clave-de-prueba")
                .getId();
    }

    private void comprobarSaldos(String saldoAna, String saldoLuis) {
        assertThat(cuentas.buscar(ana).getSaldo()).isEqualByComparingTo(saldoAna);
        assertThat(cuentas.buscar(luis).getSaldo()).isEqualByComparingTo(saldoLuis);
    }
}