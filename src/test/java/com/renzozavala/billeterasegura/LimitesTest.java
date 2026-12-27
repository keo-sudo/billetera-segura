package com.renzozavala.billeterasegura;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresDePrueba.class)
class LimitesTest {

    @Autowired
    MockMvc mvc;

    @Test
    void cortaElLoginDesdeUnaMismaConexionAunqueCambieElCorreo() throws Exception {
        for (int i = 0; i < 10; i++) {
            entrar(correoNuevo(), "10.1.1.1").andExpect(status().isUnauthorized());
        }

        entrar(correoNuevo(), "10.1.1.1").andExpect(status().isTooManyRequests());
        entrar(correoNuevo(), "10.1.1.2").andExpect(status().isUnauthorized());
    }

    @Test
    void cortaElLoginAUnCorreoAunqueCambieLaConexion() throws Exception {
        String correo = correoNuevo();
        for (int i = 0; i < 8; i++) {
            entrar(correo, "10.2.2." + i).andExpect(status().isUnauthorized());
        }

        entrar(correo, "10.2.2.100").andExpect(status().isTooManyRequests());
    }

    @Test
    void cortaLasBusquedasDeCelularesSoloAlQueAbusa() throws Exception {
        String curioso = UUID.randomUUID().toString();
        for (int i = 0; i < 30; i++) {
            buscarCelular(curioso).andExpect(status().isNotFound());
        }

        buscarCelular(curioso).andExpect(status().isTooManyRequests());
        buscarCelular(UUID.randomUUID().toString()).andExpect(status().isNotFound());
    }

    private ResultActions entrar(String correo, String ip) throws Exception {
        String json = """
                {"correo":"%s","contrasena":"clave-incorrecta"}
                """.formatted(correo);
        return mvc.perform(post("/api/auth/login")
                .with(pedido -> {
                    pedido.setRemoteAddr(ip);
                    return pedido;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private ResultActions buscarCelular(String usuario) throws Exception {
        return mvc.perform(get("/api/cuentas/por-celular/999999999")
                .with(jwt().jwt(token -> token.subject(usuario))));
    }

    private static String correoNuevo() {
        return UUID.randomUUID() + "@example.com";
    }
}