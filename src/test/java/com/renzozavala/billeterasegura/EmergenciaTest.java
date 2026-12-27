package com.renzozavala.billeterasegura;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.renzozavala.billeterasegura.cuenta.CuentaService;
import com.renzozavala.billeterasegura.error.SaldoInsuficienteException;
import com.renzozavala.billeterasegura.pin.ModoEmergencia;
import com.renzozavala.billeterasegura.pin.PinService;
import com.renzozavala.billeterasegura.transferencia.CrearTransferenciaRequest;
import com.renzozavala.billeterasegura.transferencia.EsperaService;
import com.renzozavala.billeterasegura.transferencia.MovimientoResponse;
import com.renzozavala.billeterasegura.transferencia.Transferencia;
import com.renzozavala.billeterasegura.transferencia.TransferenciaService;
import com.renzozavala.billeterasegura.usuario.AuthService;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

/** Hace de ladron: con el PIN de emergencia no debe poder ver ni mover el dinero real. */
@SpringBootTest(properties = "app.antifraude.umbral=101")
@AutoConfigureMockMvc
@Import(PostgresDePrueba.class)
class EmergenciaTest {

    private static final String CONTRASENA = "una-clave-de-prueba";
    private static final String NORMAL = "482915";
    private static final String EMERGENCIA = "730264";

    @Autowired
    MockMvc mvc;

    @Autowired
    CuentaService cuentas;

    @Autowired
    AuthService usuarios;

    @Autowired
    PinService pines;

    @Autowired
    ModoEmergencia emergencia;

    @Autowired
    TransferenciaService transferencias;

    @Autowired
    EsperaService espera;

    @Autowired
    JwtDecoder lector;

    String correoAna;
    UUID usuarioAna;
    UUID usuarioLuis;
    UUID ana;
    UUID luis;

    @BeforeEach
    void preparar() {
        correoAna = UUID.randomUUID() + "@example.com";
        usuarioAna = registrar("Ana", correoAna);
        usuarioLuis = registrar("Luis", UUID.randomUUID() + "@example.com");
        ana = cuentas.crear("Ana", usuarioAna).getId();
        luis = cuentas.crear("Luis", usuarioLuis).getId();
        pines.configurar(usuarioAna, CONTRASENA, NORMAL, EMERGENCIA, new BigDecimal("80"));
    }

    @Test
    void conPinConfiguradoLaContrasenaSolaNoAbreLaCuenta() throws Exception {
        AuthService.Sesion sesion = usuarios.entrar(correoAna, CONTRASENA);
        assertThat(sesion.pidePin()).isTrue();

        mvc.perform(get("/api/cuentas/mia").header("Authorization", "Bearer " + sesion.token()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/pin").header("Authorization", "Bearer " + sesion.token()))
                .andExpect(status().isOk());

        verSaldo(pines.entrar(usuarioAna, NORMAL), 1000.0);
    }

    @Test
    void losDosPinRespondenLoMismoPeroUnoMuestraElSenuelo() throws Exception {
        String conNormal = pines.entrar(usuarioAna, NORMAL);
        String conEmergencia = pines.entrar(usuarioAna, EMERGENCIA);

        assertThat(lector.decode(conEmergencia).getClaims().keySet())
                .isEqualTo(lector.decode(conNormal).getClaims().keySet());
        verSaldo(conEmergencia, 80.0);
        // Una sesion que ya estaba abierta tambien queda protegida.
        verSaldo(conNormal, 80.0);
        assertThat(cuentas.buscar(ana).getSaldo()).isEqualByComparingTo("1000");
    }

    @Test
    void elLadronSoloPuedeEnviarElSenuelo() {
        pines.entrar(usuarioAna, EMERGENCIA);

        assertThatThrownBy(() -> enviar(ana, luis, "80.01")).isInstanceOf(SaldoInsuficienteException.class);
        Transferencia envio = enviar(ana, luis, "80");
        assertThatThrownBy(() -> enviar(ana, luis, "0.01")).isInstanceOf(SaldoInsuficienteException.class);

        comprobar("0", "920");
        espera.deshacer(envio.getId(), usuarioAna);
        comprobar("80", "1000");
    }

    @Test
    void elHistorialEscondeLosMontosGrandes() {
        enviar(ana, luis, "300");
        enviar(ana, luis, "20");
        pines.entrar(usuarioAna, EMERGENCIA);
        enviar(ana, luis, "30");

        assertThat(montos()).containsExactly("30.00", "20.00");
    }

    @Test
    void loQueLlegaEnLaEmergenciaSoloSeVeSiEsPequeno() {
        pines.entrar(usuarioAna, EMERGENCIA);

        espera.entregarYa(enviar(luis, ana, "500").getId(), usuarioLuis);
        espera.entregarYa(enviar(luis, ana, "5").getId(), usuarioLuis);

        comprobar("85", "1505");
        assertThat(montos()).containsExactly("5.00");
    }

    @Test
    void soloLaContrasenaConElPinNormalTerminaLaEmergencia() {
        pines.entrar(usuarioAna, EMERGENCIA);

        pines.entrar(usuarioAna, NORMAL);
        comprobar("80", "1000");
        // Responde que salio bien, para no delatar cual es el PIN de emergencia.
        pines.recuperar(usuarioAna, CONTRASENA, EMERGENCIA);
        comprobar("80", "1000");
        assertThatThrownBy(() -> pines.recuperar(usuarioAna, "otra-contrasena", NORMAL))
                .isInstanceOf(ResponseStatusException.class);
        comprobar("80", "1000");

        pines.recuperar(usuarioAna, CONTRASENA, NORMAL);
        comprobar("1000", "1000");
    }

    @Test
    void enUnaEmergenciaNoSePuedenCambiarLosPin() {
        pines.entrar(usuarioAna, EMERGENCIA);

        assertThatThrownBy(() -> pines.configurar(usuarioAna, CONTRASENA, "918273", "564738", new BigDecimal("500")))
                .hasMessageContaining("Contraseña incorrecta");
        comprobar("80", "1000");
    }

    @Test
    void elPinSeBloqueaTrasCincoErrores() {
        for (int intento = 0; intento < 5; intento++) {
            assertThatThrownBy(() -> pines.entrar(usuarioAna, "111222")).hasMessageContaining("PIN incorrecto");
        }
        assertThatThrownBy(() -> pines.entrar(usuarioAna, NORMAL)).hasMessageContaining("Demasiados intentos");
    }

    @Test
    void rechazaPinInvalidos() throws Exception {
        assertThatThrownBy(() -> pines.configurar(usuarioAna, CONTRASENA, NORMAL, NORMAL, BigDecimal.TEN))
                .hasMessageContaining("distintos");
        assertThatThrownBy(() -> pines.configurar(usuarioAna, CONTRASENA, "123456", NORMAL, BigDecimal.TEN))
                .hasMessageContaining("difícil");

        mvc.perform(put("/api/pin")
                        .header("Authorization", "Bearer " + pines.entrar(usuarioAna, NORMAL))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"contrasena":"%s","pin":"12ab","pinEmergencia":"730264","montoSenuelo":80}
                                """.formatted(CONTRASENA)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.pin").exists());
    }

    @Test
    void entrarPorLaApiDevuelveUnTokenQueAbreLaCuenta() throws Exception {
        String cuerpo = mvc.perform(post("/api/pin/entrar")
                        .header("Authorization", "Bearer " + usuarios.entrar(correoAna, CONTRASENA).token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pin\":\"" + EMERGENCIA + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pidePin").value(false))
                .andReturn()
                .getResponse()
                .getContentAsString();

        verSaldo(cuerpo.replaceAll(".*\"token\":\"([^\"]+)\".*", "$1"), 80.0);
    }

    @Test
    void activarMientrasSaleUnEnvioGrandeNuncaMuestraMasDelSenuelo() throws Exception {
        for (int vuelta = 0; vuelta < 5; vuelta++) {
            preparar();
            CountDownLatch salida = new CountDownLatch(1);
            try (var hilos = Executors.newFixedThreadPool(2)) {
                hilos.submit(() -> {
                    salida.await();
                    return enviar(ana, luis, "700");
                });
                hilos.submit(() -> {
                    salida.await();
                    return pines.entrar(usuarioAna, EMERGENCIA);
                });
                salida.countDown();
            }
            assertThat(emergencia.saldoVisible(cuentas.buscar(ana))).isEqualByComparingTo("80");
            assertThat(montos()).isEmpty();
        }
    }

    private Transferencia enviar(UUID origen, UUID destino, String monto) {
        return transferencias.transferir(
                UUID.randomUUID(), new CrearTransferenciaRequest(origen, destino, new BigDecimal(monto), "Prueba"));
    }

    private List<String> montos() {
        return transferencias.movimientos(ana, 0, 20).stream()
                .map(MovimientoResponse::monto)
                .map(BigDecimal::toPlainString)
                .toList();
    }

    private void comprobar(String visible, String real) {
        assertThat(emergencia.saldoVisible(cuentas.buscar(ana))).isEqualByComparingTo(visible);
        assertThat(cuentas.buscar(ana).getSaldo()).isEqualByComparingTo(real);
    }

    private void verSaldo(String token, double esperado) throws Exception {
        mvc.perform(get("/api/cuentas/mia").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(esperado));
    }

    private UUID registrar(String nombre, String correo) {
        return usuarios.registrar(nombre, correo, DatosDePrueba.celular(), CONTRASENA).getId();
    }
}
