package com.renzozavala.billeterasegura;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresDePrueba.class)
class AuthTest {

    static final String CONTRASENA = "una-clave-de-prueba";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    String correo;

    @BeforeEach
    void registrar() throws Exception {
        correo = UUID.randomUUID() + "@example.com";
        registrar(correo).andExpect(status().isCreated()).andExpect(jsonPath("$.rol").value("CLIENTE"));
    }

    @Test
    void entraYVeSusDatosConElToken() throws Exception {
        String respuesta = entrar(correo, CONTRASENA)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String token = JsonPath.read(respuesta, "$.token");

        mvc.perform(get("/api/auth/yo").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correo").value(correo));
    }

    @Test
    void rechazaContrasenaIncorrectaYCorreoDesconocido() throws Exception {
        entrar(correo, "otra-clave-distinta").andExpect(status().isUnauthorized());
        entrar("nadie-" + correo, CONTRASENA).andExpect(status().isUnauthorized());
    }

    @Test
    void sinTokenNoMuestraDatos() throws Exception {
        mvc.perform(get("/api/auth/yo")).andExpect(status().isUnauthorized());
    }

    @Test
    void rechazaUnCorreoRepetidoAunqueCambienLasMayusculas() throws Exception {
        registrar(correo.toUpperCase()).andExpect(status().isConflict());
    }

    @Test
    void noGuardaLaContrasenaEnTextoPlano() {
        String hash = jdbc.queryForObject(
                "SELECT contrasena_hash FROM usuarios WHERE correo = ?", String.class, correo);

        assertThat(hash).startsWith("$2").doesNotContain(CONTRASENA);
    }

    private ResultActions registrar(String correo) throws Exception {
        return enviar("/api/auth/registro", """
                                {"nombre":"Ana","correo":"%s","celular":"%s","contrasena":"%s"}
                """.formatted(correo, DatosDePrueba.celular(), CONTRASENA));
    }

    private ResultActions entrar(String correo, String contrasena) throws Exception {
        return enviar("/api/auth/login", """
                {"correo":"%s","contrasena":"%s"}
                """.formatted(correo, contrasena));
    }

    private ResultActions enviar(String ruta, String json) throws Exception {
        return mvc.perform(post(ruta).contentType(MediaType.APPLICATION_JSON).content(json));
    }
}