package com.renzozavala.billeterasegura;

import static org.assertj.core.api.Assertions.assertThat;

import com.renzozavala.billeterasegura.antifraude.Antifraude;
import com.renzozavala.billeterasegura.antifraude.EvaluacionRepository;
import com.renzozavala.billeterasegura.antifraude.EvaluacionRiesgo;
import com.renzozavala.billeterasegura.antifraude.EvaluadorRiesgo.Resultado;
import com.renzozavala.billeterasegura.antifraude.Motivo;
import com.renzozavala.billeterasegura.cuenta.CuentaService;
import com.renzozavala.billeterasegura.transferencia.CrearTransferenciaRequest;
import com.renzozavala.billeterasegura.transferencia.EstadoTransferencia;
import com.renzozavala.billeterasegura.transferencia.Transferencia;
import com.renzozavala.billeterasegura.transferencia.TransferenciaService;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = "app.espera.monto-minimo=1000000")
@AutoConfigureMockMvc
@Import(PostgresDePrueba.class)
class AntifraudeTest {

    @Autowired
    CuentaService cuentas;

    @Autowired
    TransferenciaService transferencias;

    @Autowired
    EvaluacionRepository evaluaciones;

    @Autowired
    Antifraude antifraude;

    @Autowired
    JdbcTemplate jdbc;

    UUID ana;
    UUID luis;

    @BeforeEach
    void crearCuentas() {
        ana = cuentas.crear("Ana").getId();
        luis = cuentas.crear("Luis").getId();
    }

    @Test
    void dejaPasarUnEnvioNormal() {
        Transferencia envio = enviar(ana, luis, "49");

        assertThat(envio.getEstado()).isEqualTo(EstadoTransferencia.COMPLETADA);
        assertThat(evaluacionDe(envio).getPuntaje()).isEqualTo(20);
        assertThat(codigosDe(envio)).containsExactly("DESTINATARIO_NUEVO");
        comprobarSaldos("951", "1049");
    }

    @Test
    void retieneUnMontoAltoQueVaciaLaCuentaHaciaAlguienNuevo() {
        Transferencia envio = enviar(ana, luis, "950");

        assertThat(envio.getEstado()).isEqualTo(EstadoTransferencia.RETENIDA);
        assertThat(evaluacionDe(envio).getPuntaje()).isEqualTo(75);
        assertThat(codigosDe(envio)).containsExactly("MONTO_ALTO", "VACIA_CUENTA", "DESTINATARIO_NUEVO");
        // Sale de Ana, pero todavia no le llega a Luis.
        comprobarSaldos("50", "1000");
    }

    @Test
    void retieneUnMontoInusualEnMedioDeUnaRafaga() {
        for (int i = 0; i < 5; i++) {
            assertThat(enviar(ana, luis, "10").getEstado()).isEqualTo(EstadoTransferencia.COMPLETADA);
        }

        Transferencia envio = enviar(ana, luis, "300");

        assertThat(envio.getEstado()).isEqualTo(EstadoTransferencia.RETENIDA);
        assertThat(codigosDe(envio)).containsExactly("MONTO_INUSUAL", "RAFAGA");
    }

    @Test
    void retieneUnMontoAltoHaciaUnaCuentaPuente() {
        for (String nombre : List.of("Rosa", "Carlos", "Elena")) {
            enviar(cuentas.crear(nombre).getId(), luis, "10");
        }

        Transferencia envio = enviar(ana, luis, "500");

        assertThat(envio.getEstado()).isEqualTo(EstadoTransferencia.RETENIDA);
        assertThat(codigosDe(envio)).containsExactly("MONTO_ALTO", "CUENTA_PUENTE", "DESTINATARIO_NUEVO");
    }

    @Test
    void repetirUnEnvioRetenidoNoLoCobraDosVeces() {
        UUID clave = UUID.randomUUID();
        var datos = new CrearTransferenciaRequest(ana, luis, new BigDecimal("950"), "Prueba");

        UUID primero = transferencias.transferir(clave, datos).getId();
        UUID segundo = transferencias.transferir(clave, datos).getId();

        assertThat(segundo).isEqualTo(primero);
        comprobarSaldos("50", "1000");
    }

    @Test
    void elLibroCuadraAunqueHayaDineroRetenido() {
        enviar(ana, luis, "950");

        Integer descuadradas = jdbc.queryForObject(
                """
                SELECT count(*) FROM cuentas c
                WHERE c.saldo <> (SELECT coalesce(sum(a.monto), 0) FROM asientos a WHERE a.cuenta_id = c.id)
                """,
                Integer.class);
        assertThat(descuadradas).isZero();
    }

    @Test
    void unPuntajeMaximoDeLaIaNoRetienePorSiSolo() {
        assertThat(antifraude.debeRetener(List.of(new Resultado("IA", "v1", 100, List.of())), true)).isFalse();
    }

    private Transferencia enviar(UUID origen, UUID destino, String monto) {
        return transferencias.transferir(
                UUID.randomUUID(), new CrearTransferenciaRequest(origen, destino, new BigDecimal(monto), "Prueba"));
    }

    private EvaluacionRiesgo evaluacionDe(Transferencia envio) {
        return evaluaciones.findByTransferenciaId(envio.getId()).getFirst();
    }

    private List<String> codigosDe(Transferencia envio) {
        return evaluacionDe(envio).getMotivos().stream().map(Motivo::codigo).toList();
    }

    private void comprobarSaldos(String saldoAna, String saldoLuis) {
        assertThat(cuentas.buscar(ana).getSaldo()).isEqualByComparingTo(saldoAna);
        assertThat(cuentas.buscar(luis).getSaldo()).isEqualByComparingTo(saldoLuis);
    }
}
