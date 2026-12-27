package com.renzozavala.billeterasegura;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.renzozavala.billeterasegura.cuenta.CuentaService;
import com.renzozavala.billeterasegura.usuario.AuthService;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

// Sin retenciones ni esperas: aqui se prueban solo las transferencias.
@SpringBootTest(properties = {"app.antifraude.umbral=101", "app.espera.monto-minimo=1000000"})
@AutoConfigureMockMvc
@Import(PostgresDePrueba.class)
class TransferenciasTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    CuentaService cuentas;

    @Autowired
    AuthService usuarios;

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
    void creaUnaCuentaConMilSolesFicticios() throws Exception {
        UUID rosa = registrar("Rosa");

        mvc.perform(post("/api/cuentas").with(como(rosa)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.titular").value("Rosa"))
                .andExpect(jsonPath("$.saldo").value(1000.00));
    }

    @Test
    void noCreaDosCuentasParaElMismoUsuario() throws Exception {
        mvc.perform(post("/api/cuentas").with(como(usuarioAna))).andExpect(status().isConflict());
    }

    @Test
    void transfiereCincuentaSolesYAmbosSaldosCuadran() throws Exception {
        transferir(usuarioAna, ana, luis, "50.00").andExpect(status().isCreated());

        comprobarSaldos("950.00", "1050.00");
    }

    @Test
    void permiteEnviarTodoElSaldo() throws Exception {
        transferir(usuarioAna, ana, luis, "1000.00").andExpect(status().isCreated());

        comprobarSaldos("0.00", "2000.00");
    }

    @Test
    void rechazaUnEnvioMayorAlSaldoSinMoverDinero() throws Exception {
        transferir(usuarioAna, ana, luis, "1000.01").andExpect(status().isUnprocessableContent());

        comprobarSaldos("1000.00", "1000.00");
        mvc.perform(get("/api/cuentas/{id}/movimientos", ana).with(como(usuarioAna)))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-50", "10.001"})
    void rechazaMontosInvalidos(String monto) throws Exception {
        transferir(usuarioAna, ana, luis, monto)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.monto").exists());

        comprobarSaldos("1000.00", "1000.00");
    }

    @Test
    void rechazaEnviarseASiMismo() throws Exception {
        transferir(usuarioAna, ana, ana, "10").andExpect(status().isBadRequest());
    }

    @Test
    void rechazaUnaCuentaQueNoExiste() throws Exception {
        transferir(usuarioAna, ana, UUID.randomUUID(), "10").andExpect(status().isNotFound());

        comprobarSaldos("1000.00", "1000.00");
    }

    @Test
    void elHistorialMuestraElMovimientoDesdeCadaCuenta() throws Exception {
        transferir(usuarioAna, ana, luis, "50.00");
        transferir(usuarioLuis, luis, ana, "20.00");

        mvc.perform(get("/api/cuentas/{id}/movimientos", ana).with(como(usuarioAna)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].tipo").value("RECIBIDA"))
                .andExpect(jsonPath("$[0].monto").value(20.00))
                .andExpect(jsonPath("$[1].tipo").value("ENVIADA"))
                .andExpect(jsonPath("$[1].contraparte").value("Luis"));

        mvc.perform(get("/api/cuentas/{id}/movimientos", luis).param("tamano", "1").with(como(usuarioLuis)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].tipo").value("ENVIADA"));
    }

    private ResultActions transferir(UUID usuario, UUID origen, UUID destino, String monto) throws Exception {
        String json = """
                {"cuentaOrigenId":"%s","cuentaDestinoId":"%s","monto":%s,"concepto":"Prueba"}
                """.formatted(origen, destino, monto);
        return mvc.perform(post("/api/transferencias")
                .with(como(usuario))
                .header("Idempotency-Key", UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private UUID registrar(String nombre) {
               return usuarios.registrar(nombre, UUID.randomUUID() + "@example.com", DatosDePrueba.celular(), "una-clave-de-prueba").getId();
    }

    private static RequestPostProcessor como(UUID usuarioId) {
        return jwt().jwt(token -> token.subject(usuarioId.toString()));
    }

    private void comprobarSaldos(String saldoAna, String saldoLuis) {
        assertThat(cuentas.buscar(ana).getSaldo()).isEqualByComparingTo(saldoAna);
        assertThat(cuentas.buscar(luis).getSaldo()).isEqualByComparingTo(saldoLuis);
    }
}