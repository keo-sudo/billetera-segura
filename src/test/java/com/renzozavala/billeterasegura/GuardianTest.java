package com.renzozavala.billeterasegura;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.renzozavala.billeterasegura.cuenta.CuentaService;
import com.renzozavala.billeterasegura.guardian.GuardianService;
import com.renzozavala.billeterasegura.pin.PinService;
import com.renzozavala.billeterasegura.transferencia.CrearTransferenciaRequest;
import com.renzozavala.billeterasegura.transferencia.EsperaService;
import com.renzozavala.billeterasegura.transferencia.EstadoTransferencia;
import com.renzozavala.billeterasegura.transferencia.RevisionService;
import com.renzozavala.billeterasegura.transferencia.RevisionTarea;
import com.renzozavala.billeterasegura.transferencia.Transferencia;
import com.renzozavala.billeterasegura.transferencia.TransferenciaRepository;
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
import org.springframework.test.web.servlet.MockMvc;

/** Ana es la protegida, Rosa su guardiana y Luis quien recibe. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresDePrueba.class)
class GuardianTest {

    private static final String CONTRASENA = "una-clave-de-prueba";

    @Autowired
    MockMvc mvc;

    @Autowired
    CuentaService cuentas;

    @Autowired
    AuthService usuarios;

    @Autowired
    GuardianService guardianes;

    @Autowired
    RevisionService revision;

    @Autowired
    RevisionTarea tarea;

    @Autowired
    EsperaService espera;

    @Autowired
    PinService pines;

    @Autowired
    TransferenciaService servicio;

    @Autowired
    TransferenciaRepository transferencias;

    @Autowired
    JdbcTemplate jdbc;

    String celularRosa;
    UUID usuarioAna;
    UUID usuarioRosa;
    UUID usuarioLuis;
    UUID ana;
    UUID rosa;
    UUID luis;

    @BeforeEach
    void preparar() {
        celularRosa = DatosDePrueba.celular();
        usuarioAna = registrar("Ana", DatosDePrueba.celular());
        usuarioRosa = registrar("Rosa", celularRosa);
        usuarioLuis = registrar("Luis", DatosDePrueba.celular());
        ana = cuentas.crear("Ana", usuarioAna).getId();
        rosa = cuentas.crear("Rosa", usuarioRosa).getId();
        luis = cuentas.crear("Luis", usuarioLuis).getId();
        guardianes.invitar(usuarioAna, CONTRASENA, celularRosa);
        guardianes.aceptar(usuarioRosa, usuarioAna);
    }

    @Test
    void elGuardianApruebaYElDineroLlega() {
        UUID envio = enviarSospechoso(luis);
        comprobarSaldos("50", "1000");

        revision.aprobar(envio, usuarioRosa);

        comprobarEstado(envio, EstadoTransferencia.COMPLETADA);
        assertThat(transferencias.findById(envio).orElseThrow().getRevisadaPor()).isEqualTo(usuarioRosa);
        comprobarSaldos("50", "1950");
        assertThatThrownBy(() -> revision.aprobar(envio, usuarioRosa)).hasMessageContaining("ya no está en revisión");
        assertThatThrownBy(() -> revision.rechazar(envio, usuarioRosa)).hasMessageContaining("ya no está en revisión");
        comprobarSaldos("50", "1950");
    }

    @Test
    void conGuardianSeRetieneUnMontoAltoHaciaAlguienNuevo() {
        assertThat(enviar(ana, luis, "600").getEstado()).isEqualTo(EstadoTransferencia.RETENIDA);
        // Rosa no tiene guardian: el mismo envio solo espera el minuto para deshacer.
        assertThat(enviar(rosa, luis, "600").getEstado()).isEqualTo(EstadoTransferencia.EN_ESPERA);
    }

    @Test
    void elGuardianRechazaYElDineroVuelve() {
        UUID envio = enviarSospechoso(luis);

        revision.rechazar(envio, usuarioRosa);

        comprobarEstado(envio, EstadoTransferencia.RECHAZADA);
        comprobarSaldos("1000", "1000");
    }

    @Test
    void sinAceptarLaInvitacionNoVeNiDecide() {
        guardianes.dejarDeCuidar(usuarioRosa, usuarioAna);
        guardianes.invitar(usuarioAna, CONTRASENA, celularRosa);
        UUID envio = enviarSospechoso(luis);

        assertThat(revision.pendientes(usuarioRosa)).isEmpty();
        assertThatThrownBy(() -> revision.aprobar(envio, usuarioRosa)).hasMessageContaining("No existe ese envío");
        assertThatThrownBy(() -> guardianes.aceptar(usuarioLuis, usuarioAna))
                .hasMessageContaining("No existe esa invitación");
    }

    @Test
    void soloElGuardianPuedeAprobar() {
        UUID envio = enviarSospechoso(luis);

        for (UUID intruso : new UUID[] {usuarioAna, usuarioLuis}) {
            assertThatThrownBy(() -> revision.aprobar(envio, intruso)).hasMessageContaining("No existe ese envío");
        }
        assertThatThrownBy(() -> espera.entregarYa(envio, usuarioAna)).hasMessageContaining("no se puede entregar");
        comprobarSaldos("50", "1000");
    }

    @Test
    void elGuardianNoApruebaUnEnvioDirigidoAEl() {
        UUID envio = enviarSospechoso(rosa);

        assertThat(revision.pendientes(usuarioRosa).getFirst().esParaMi()).isTrue();
        assertThatThrownBy(() -> revision.aprobar(envio, usuarioRosa)).hasMessageContaining("dirigido a ti");
        assertThat(cuentas.buscar(rosa).getSaldo()).isEqualByComparingTo("1000");
    }

    @Test
    void quienEnviaPuedeCancelarloMientrasEstaRetenido() {
        UUID envio = enviarSospechoso(luis);

        espera.deshacer(envio, usuarioAna);

        comprobarEstado(envio, EstadoTransferencia.DESHECHA);
        comprobarSaldos("1000", "1000");
        assertThatThrownBy(() -> revision.aprobar(envio, usuarioRosa)).hasMessageContaining("ya no está en revisión");
    }

    @Test
    void siNadieRespondeElDineroVuelve() {
        UUID envio = enviarSospechoso(luis);
        tarea.devolverSinRespuesta();
        comprobarEstado(envio, EstadoTransferencia.RETENIDA);

        jdbc.update("UPDATE transferencias SET creada_en = now() - interval '25 hours' WHERE id = ?", envio);
        assertThatThrownBy(() -> revision.aprobar(envio, usuarioRosa)).hasMessageContaining("ya no está en revisión");
        tarea.devolverSinRespuesta();

        comprobarEstado(envio, EstadoTransferencia.RECHAZADA);
        comprobarSaldos("1000", "1000");
    }

    @Test
    void quitarAlGuardianPideContrasenaYTarda() {
        assertThatThrownBy(() -> guardianes.quitar(usuarioAna, "otra-contrasena"))
                .hasMessageContaining("Contraseña incorrecta");

        guardianes.quitar(usuarioAna, CONTRASENA);
        assertThatThrownBy(() -> guardianes.invitar(usuarioAna, CONTRASENA, celularRosa))
                .hasMessageContaining("Ya tienes un guardián");
        assertThat(guardianes.puedeRevisar(usuarioRosa, usuarioAna)).isTrue();

        jdbc.update("UPDATE guardianes SET termina_en = now() - interval '1 second' WHERE protegido_id = ?", usuarioAna);
        assertThat(guardianes.puedeRevisar(usuarioRosa, usuarioAna)).isFalse();
        assertThat(guardianes.miGuardian(usuarioAna)).isEmpty();
        guardianes.invitar(usuarioAna, CONTRASENA, celularRosa);
    }

    @Test
    void elPinDeEmergenciaAvisaAlGuardianSinDelatarse() {
        crearPin(usuarioAna);
        assertThat(guardianes.aQuienesCuido(usuarioRosa).getFirst().emergenciaDesde()).isNull();

        pines.entrar(usuarioAna, "730264");

        assertThat(guardianes.aQuienesCuido(usuarioRosa).getFirst().emergenciaDesde()).isNotNull();
        assertThatThrownBy(() -> guardianes.quitar(usuarioAna, CONTRASENA))
                .hasMessageContaining("Contraseña incorrecta");
    }

    @Test
    void unGuardianEnEmergenciaNoPuedeDecidir() {
        UUID envio = enviarSospechoso(luis);
        crearPin(usuarioRosa);
        pines.entrar(usuarioRosa, "730264");

        assertThat(revision.pendientes(usuarioRosa)).isEmpty();
        assertThatThrownBy(() -> revision.aprobar(envio, usuarioRosa)).hasMessageContaining("No existe ese envío");
    }

    @Test
    void elPanelExplicaElMotivoSinMostrarElSaldo() throws Exception {
        enviarSospechoso(luis);

        String cuerpo = mvc.perform(get("/api/guardian").with(jwt().jwt(t -> t.subject(usuarioRosa.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.miGuardian").isEmpty())
                .andExpect(jsonPath("$.aQuienesCuido[0].nombre").value("Ana"))
                .andExpect(jsonPath("$.porRevisar[0].de").value("Ana"))
                .andExpect(jsonPath("$.porRevisar[0].para").value("Luis"))
                .andExpect(jsonPath("$.porRevisar[0].motivos[1]").value("Se queda casi sin dinero"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(cuerpo).doesNotContain("saldo", "50.00\"", "1000");
    }

    @Test
    void aprobarYCancelarALaVezNoCreaNiPierdeDinero() throws Exception {
        for (int vuelta = 0; vuelta < 10; vuelta++) {
            preparar();
            UUID envio = enviarSospechoso(luis);
            CountDownLatch salida = new CountDownLatch(1);
            try (var hilos = Executors.newFixedThreadPool(2)) {
                hilos.submit(() -> {
                    salida.await();
                    revision.aprobar(envio, usuarioRosa);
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

    /** Monto alto, que vacia la cuenta y hacia alguien nuevo: el antifraude lo retiene. */
    private UUID enviarSospechoso(UUID destino) {
        Transferencia envio = enviar(ana, destino, "950");
        assertThat(envio.getEstado()).isEqualTo(EstadoTransferencia.RETENIDA);
        return envio.getId();
    }

    private Transferencia enviar(UUID origen, UUID destino, String monto) {
        return servicio.transferir(
                UUID.randomUUID(), new CrearTransferenciaRequest(origen, destino, new BigDecimal(monto), "Prueba"));
    }

    private void crearPin(UUID usuarioId) {
        pines.configurar(usuarioId, CONTRASENA, "482915", "730264", new BigDecimal("80"));
    }

    private void comprobarEstado(UUID envio, EstadoTransferencia esperado) {
        assertThat(transferencias.findById(envio).orElseThrow().getEstado()).isEqualTo(esperado);
    }

    private void comprobarSaldos(String saldoAna, String saldoLuis) {
        assertThat(cuentas.buscar(ana).getSaldo()).isEqualByComparingTo(saldoAna);
        assertThat(cuentas.buscar(luis).getSaldo()).isEqualByComparingTo(saldoLuis);
    }

    private UUID registrar(String nombre, String celular) {
        return usuarios.registrar(nombre, UUID.randomUUID() + "@example.com", celular, CONTRASENA).getId();
    }
}
