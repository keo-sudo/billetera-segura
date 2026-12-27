package com.renzozavala.billeterasegura;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.renzozavala.billeterasegura.cuenta.CuentaService;
import com.renzozavala.billeterasegura.transferencia.CrearTransferenciaRequest;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = "app.espera.monto-minimo=1000000")
@AutoConfigureMockMvc
@Import(PostgresDePrueba.class)
class ContactosTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    CuentaService cuentas;

    @Autowired
    AuthService usuarios;

    @Autowired
    TransferenciaService transferencias;

    UUID usuarioAna;
    UUID usuarioLuis;

    @BeforeEach
    void preparar() {
        usuarioAna = registrar("Ana");
        usuarioLuis = registrar("Luis");
        UUID usuarioRosa = registrar("Rosa");
        UUID ana = cuentas.crear("Ana", usuarioAna).getId();
        UUID luis = cuentas.crear("Luis", usuarioLuis).getId();
        UUID rosa = cuentas.crear("Rosa", usuarioRosa).getId();

        enviar(ana, luis);
        enviar(ana, luis);
        enviar(ana, rosa);
    }

    @Test
    void muestraCadaContactoUnaVezYElMasRecientePrimero() throws Exception {
        contactosDe(usuarioAna)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].nombre", contains("Rosa", "Luis")));
    }

    @Test
    void recibirDineroNoAgregaContactos() throws Exception {
        contactosDe(usuarioLuis).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    private ResultActions contactosDe(UUID usuarioId) throws Exception {
        return mvc.perform(get("/api/contactos").with(jwt().jwt(token -> token.subject(usuarioId.toString()))));
    }

    private void enviar(UUID origen, UUID destino) {
        transferencias.transferir(
                UUID.randomUUID(), new CrearTransferenciaRequest(origen, destino, BigDecimal.TEN, "Prueba"));
    }

    private UUID registrar(String nombre) {
        return usuarios.registrar(
                        nombre, UUID.randomUUID() + "@example.com", DatosDePrueba.celular(), "una-clave-de-prueba")
                .getId();
    }
}