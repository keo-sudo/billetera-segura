package com.renzozavala.billeterasegura;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresDePrueba.class)
class DestinatarioTest {

    static final String RUTA = "/api/cuentas/por-celular/{celular}";

    @Autowired
    MockMvc mvc;

    @Autowired
    CuentaService cuentas;

    @Autowired
    AuthService usuarios;

    String celular;
    UUID cuentaAna;

    @BeforeEach
    void preparar() {
        celular = DatosDePrueba.celular();
        UUID usuarioAna = registrar(celular);
        cuentaAna = cuentas.crear("Ana Quispe", usuarioAna).getId();
    }

    @Test
    void muestraElNombrePeroNoElSaldo() throws Exception {
        mvc.perform(get(RUTA, celular).with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Ana Quispe"))
                .andExpect(jsonPath("$.cuentaId").value(cuentaAna.toString()))
                .andExpect(jsonPath("$.saldo").doesNotExist());
    }

    @Test
    void avisaSiNadieTieneEseCelular() throws Exception {
        mvc.perform(get(RUTA, "999999999").with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString())))).andExpect(status().isNotFound());
    }

    @Test
    void rechazaUnCelularMalEscrito() throws Exception {
        mvc.perform(get(RUTA, "12345").with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString())))).andExpect(status().isBadRequest());
    }

    @Test
    void sinTokenNoSePuedeBuscar() throws Exception {
        mvc.perform(get(RUTA, celular)).andExpect(status().isUnauthorized());
    }

    @Test
    void noPermiteDosUsuariosConElMismoCelular() {
        assertThatThrownBy(() -> registrar(celular)).isInstanceOf(ResponseStatusException.class);
    }

    private UUID registrar(String numero) {
        return usuarios.registrar("Ana Quispe", UUID.randomUUID() + "@example.com", numero, "una-clave-de-prueba")
                .getId();
    }
}