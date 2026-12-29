package com.renzozavala.billeterasegura;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.renzozavala.billeterasegura.cuenta.CuentaService;
import com.renzozavala.billeterasegura.pin.PinService;
import com.renzozavala.billeterasegura.usuario.AuthService;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.server.ResponseStatusException;

/** Hace de atacante contra la billetera. Cada prueba es un ataque que debe fallar. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresDePrueba.class)
class AtaquesTest {

    private static final String CONTRASENA = "una-clave-de-prueba";
    private static final String PIN = "482915";
    private static final String INYECCION = "' OR '1'='1";

    @Autowired
    MockMvc mvc;

    @Autowired
    CuentaService cuentas;

    @Autowired
    AuthService usuarios;

    @Autowired
    PinService pines;

    @Autowired
    JwtDecoder lector;

    UUID ana;
    UUID cuentaAna;
    String tokenAna;
    String tokenLadron;

    @BeforeEach
    void preparar() {
        ana = registrar("Ana");
        cuentaAna = cuentas.crear("Ana", ana).getId();
        pines.configurar(ana, CONTRASENA, PIN, "730264", new BigDecimal("80"));
        tokenAna = usuarios.tokenConPin(ana);
        UUID ladron = registrar("Ladron");
        cuentas.crear("Ladron", ladron);
        tokenLadron = usuarios.tokenConPin(ladron);
    }

    @Test
    void cambiarElIdNoMuestraLaCuentaDeOtro() throws Exception {
        pedirCuenta(tokenAna).andExpect(status().isOk());
        // Responde 404 y no 403, para no confirmar que esa cuenta existe.
        pedirCuenta(tokenLadron).andExpect(status().isNotFound());
    }

    @Test
    void laInyeccionSqlSeTrataComoTexto() throws Exception {
        mvc.perform(get("/api/cuentas/por-celular/{celular}", INYECCION).header("Authorization", "Bearer " + tokenLadron))
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.titular").doesNotExist());

        assertThatThrownBy(() -> usuarios.entrar(INYECCION, INYECCION)).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void elTokenCopiadoDejaDeServirAlBloquear() throws Exception {
        String copiado = tokenAna;

        String bloqueado = bloquear(tokenAna);

        pedirCuenta(copiado).andExpect(status().isUnauthorized());
        // El que queda solo sirve para poner el PIN.
        pedirCuenta(bloqueado).andExpect(status().isForbidden());
        mvc.perform(post("/api/pin/entrar").header("Authorization", "Bearer " + bloqueado)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"pin\":\"" + PIN + "\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void bloquearNoSirveParaAlargarLaSesion() throws Exception {
        Instant vence = lector.decode(tokenAna).getExpiresAt();

        String bloqueado = bloquear(tokenAna);

        assertThat(lector.decode(bloqueado).getExpiresAt()).isEqualTo(vence);
        mvc.perform(post("/api/auth/bloquear").header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void elTokenCopiadoDejaDeServirAlCerrarSesion() throws Exception {
        mvc.perform(post("/api/auth/salir").header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isNoContent());

        pedirCuenta(tokenAna).andExpect(status().isUnauthorized());
    }

    @Test
    void cerrarUnaSesionNoCierraLasDemas() throws Exception {
        String otroCelular = usuarios.tokenConPin(ana);

        bloquear(tokenAna);

        pedirCuenta(otroCelular).andExpect(status().isOk());
    }

    @Test
    void ponerElIdDeOtroEnElTokenRompeLaFirma() throws Exception {
        String[] partes = tokenLadron.split("\\.");
        String datos = new String(Base64.getUrlDecoder().decode(partes[1]), StandardCharsets.UTF_8);
        String idLadron = lector.decode(tokenLadron).getSubject();
        String cambiados = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(datos.replace(idLadron, ana.toString()).getBytes(StandardCharsets.UTF_8));

        pedirCuenta(partes[0] + "." + cambiados + "." + partes[2]).andExpect(status().isUnauthorized());
    }

    private ResultActions pedirCuenta(String token) throws Exception {
        return mvc.perform(get("/api/cuentas/{id}", cuentaAna).header("Authorization", "Bearer " + token));
    }

    private String bloquear(String token) throws Exception {
        String respuesta = mvc.perform(post("/api/auth/bloquear").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pidePin").value(true))
                .andReturn().getResponse().getContentAsString();
        return respuesta.replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");
    }

    private UUID registrar(String nombre) {
        return usuarios.registrar(nombre, UUID.randomUUID() + "@example.com", DatosDePrueba.celular(), CONTRASENA).getId();
    }
}
