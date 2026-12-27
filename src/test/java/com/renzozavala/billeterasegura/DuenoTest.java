package com.renzozavala.billeterasegura;

import static org.assertj.core.api.Assertions.assertThat;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest(properties = "app.espera.monto-minimo=1000000")
@AutoConfigureMockMvc
@Import(PostgresDePrueba.class)
class DuenoTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    CuentaService cuentas;

    @Autowired
    AuthService usuarios;

    UUID usuarioAna;
    UUID usuarioLuis;
    UUID cuentaAna;
    UUID cuentaLuis;

    @BeforeEach
    void preparar() {
        usuarioAna = registrar("Ana");
        usuarioLuis = registrar("Luis");
        cuentaAna = cuentas.crear("Ana", usuarioAna).getId();
        cuentaLuis = cuentas.crear("Luis", usuarioLuis).getId();
    }

    @Test
    void sinTokenNoSePuedeVerUnaCuenta() throws Exception {
        mvc.perform(get("/api/cuentas/{id}", cuentaAna)).andExpect(status().isUnauthorized());
    }

    @Test
    void cadaUnoVeSuCuenta() throws Exception {
        mvc.perform(get("/api/cuentas/mia").with(como(usuarioAna)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(cuentaAna.toString()));
    }

    @Test
    void luisNoVeLaCuentaDeAna() throws Exception {
        mvc.perform(get("/api/cuentas/{id}", cuentaAna).with(como(usuarioLuis)))
                .andExpect(status().isNotFound());
    }

    @Test
    void luisNoVeElHistorialDeAna() throws Exception {
        mvc.perform(get("/api/cuentas/{id}/movimientos", cuentaAna).with(como(usuarioLuis)))
                .andExpect(status().isNotFound());
    }

    @Test
    void luisNoPuedeEnviarseElDineroDeAna() throws Exception {
        String json = """
                {"cuentaOrigenId":"%s","cuentaDestinoId":"%s","monto":500}
                """.formatted(cuentaAna, cuentaLuis);

        mvc.perform(post("/api/transferencias")
                        .with(como(usuarioLuis))
                        .header("Idempotency-Key", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isNotFound());

        assertThat(cuentas.buscar(cuentaAna).getSaldo()).isEqualByComparingTo("1000");
    }

    private UUID registrar(String nombre) {
                return usuarios.registrar(nombre, UUID.randomUUID() + "@example.com", DatosDePrueba.celular(), "una-clave-de-prueba").getId();
    }

    private static RequestPostProcessor como(UUID usuarioId) {
        return jwt().jwt(token -> token.subject(usuarioId.toString()));
    }
}