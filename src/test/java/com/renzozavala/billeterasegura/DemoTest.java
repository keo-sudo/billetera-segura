package com.renzozavala.billeterasegura;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.renzozavala.billeterasegura.comprobante.ComprobanteService;
import com.renzozavala.billeterasegura.comprobante.ComprobanteService.Resultado;
import com.renzozavala.billeterasegura.cuenta.Cuenta;
import com.renzozavala.billeterasegura.cuenta.CuentaService;
import com.renzozavala.billeterasegura.demo.DemoService;
import com.renzozavala.billeterasegura.demo.DemoTarea;
import com.renzozavala.billeterasegura.error.CuentaNoEncontradaException;
import com.renzozavala.billeterasegura.guardian.GuardianService;
import com.renzozavala.billeterasegura.pin.ModoEmergencia;
import com.renzozavala.billeterasegura.pin.PinService;
import com.renzozavala.billeterasegura.transferencia.CrearTransferenciaRequest;
import com.renzozavala.billeterasegura.transferencia.RevisionService;
import com.renzozavala.billeterasegura.transferencia.TransferenciaService;
import com.renzozavala.billeterasegura.usuario.AuthService;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "app.registro.abierto=false")
@AutoConfigureMockMvc
@Import(PostgresDePrueba.class)
class DemoTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    DemoService demos;

    @Autowired
    DemoTarea tarea;

    @Autowired
    CuentaService cuentas;

    @Autowired
    AuthService usuarios;

    @Autowired
    TransferenciaService transferencias;

    @Autowired
    RevisionService revision;

    @Autowired
    GuardianService guardianes;

    @Autowired
    ComprobanteService comprobantes;

    @Autowired
    PinService pines;

    @Autowired
    ModoEmergencia emergencia;

    @Autowired
    JwtDecoder lector;

    @Autowired
    JdbcTemplate jdbc;

    String token;
    UUID visitante;

    @BeforeEach
    void crearDemo() {
        token = demos.crear();
        visitante = UUID.fromString(lector.decode(token).getSubject());
    }

    @Test
    void elVisitanteEntraConSaldoMovimientosYUnAviso() throws Exception {
        mvc.perform(get("/api/cuentas/mia").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(1145.0));

        Cuenta cuenta = cuentas.buscarDeUsuario(visitante);
        assertThat(transferencias.movimientos(cuenta.getId(), 0, 20)).hasSize(3);
        assertThat(revision.pendientes(visitante)).singleElement()
                .satisfies(envio -> assertThat(envio.para()).isEqualTo("Premios Express"));
    }

    @Test
    void elRetoDelComprobanteTieneUnoFalsoYUnoReal() {
        var capturas = demos.datosDe(visitante).capturas();

        assertThat(comprobantes.verificar(capturas.get(0).codigo(), visitante).resultado()).isEqualTo(Resultado.FALSO);
        var real = comprobantes.verificar(capturas.get(1).codigo(), visitante);
        assertThat(real.resultado()).isEqualTo(Resultado.ES_PARA_TI);
        assertThat(real.monto()).isEqualByComparingTo(capturas.get(1).montoEnLaImagen());
    }

    @Test
    void losDatosDeLaDemoSirvenParaElRetoDelPin() {
        var datos = demos.datosDe(visitante);
        Cuenta cuenta = cuentas.buscarDeUsuario(visitante);

        pines.entrar(visitante, datos.pinEmergencia());
        assertThat(emergencia.saldoVisible(cuenta)).isEqualByComparingTo("80");
        pines.recuperar(visitante, datos.contrasena(), datos.pin());
        assertThat(emergencia.saldoVisible(cuenta)).isEqualByComparingTo("1145");
    }

    @Test
    void unaDemoNoVeNiLeEnviaAOtra() throws Exception {
        UUID otro = UUID.fromString(lector.decode(demos.crear()).getSubject());
        String celularDelOtro = usuarios.buscar(otro).getCelular();
        Cuenta mia = cuentas.buscarDeUsuario(visitante);
        Cuenta suya = cuentas.buscarDeUsuario(otro);

        mvc.perform(get("/api/cuentas/por-celular/" + celularDelOtro).header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
        assertThatThrownBy(() -> transferencias.transferir(
                        UUID.randomUUID(),
                        new CrearTransferenciaRequest(mia.getId(), suya.getId(), BigDecimal.TEN, null)))
                .isInstanceOf(CuentaNoEncontradaException.class);
        assertThatThrownBy(() -> guardianes.invitar(visitante, "demo-billetera", celularDelOtro))
                .hasMessageContaining("No hay ninguna cuenta con ese celular");
    }

    @Test
    void alVencerSeBorraEnteraYNoTocaALasDemas() {
        UUID otro = UUID.fromString(lector.decode(demos.crear()).getSubject());
        comprobantes.verificar(demos.datosDe(visitante).capturas().get(1).codigo(), visitante);
        UUID demoId = jdbc.queryForObject("SELECT id FROM demos WHERE visitante_id = ?", UUID.class, visitante);
        var personas = jdbc.queryForList("SELECT usuario_id FROM demo_usuarios WHERE demo_id = ?", UUID.class, demoId);
        assertThat(personas).hasSize(4);

        tarea.borrarVencidas();
        assertThat(usuarios.buscar(visitante)).isNotNull();

        jdbc.update("UPDATE demos SET creada_en = now() - interval '25 hours' WHERE id = ?", demoId);
        tarea.borrarVencidas();

        for (UUID persona : personas) {
            assertThatThrownBy(() -> usuarios.buscar(persona)).hasMessageContaining("El usuario ya no existe");
        }
        assertThat(cuentas.buscarDeUsuario(otro).getSaldo()).isEqualByComparingTo("1145");
    }

    @Test
    void enLaVersionPublicaNoSePuedenCrearCuentas() throws Exception {
        mvc.perform(get("/api/demo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registroAbierto").value(false));
        mvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Ana","correo":"ana@example.com","celular":"987654321",
                                 "contrasena":"una-clave-de-prueba"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void probarSinRegistrarmeTieneLimitePorDireccion() throws Exception {
        for (int i = 0; i < 10; i++) {
            mvc.perform(post("/api/demo").with(pedido -> desde(pedido, "203.0.113.7"))).andExpect(status().isCreated());
        }
        mvc.perform(post("/api/demo").with(pedido -> desde(pedido, "203.0.113.7")))
                .andExpect(status().isTooManyRequests());
        mvc.perform(post("/api/demo").with(pedido -> desde(pedido, "203.0.113.8"))).andExpect(status().isCreated());
    }

    private static org.springframework.mock.web.MockHttpServletRequest desde(
            org.springframework.mock.web.MockHttpServletRequest pedido, String ip) {
        pedido.setRemoteAddr(ip);
        return pedido;
    }
}
