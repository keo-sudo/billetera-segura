package com.renzozavala.billeterasegura;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.renzozavala.billeterasegura.comprobante.ComprobanteService;
import com.renzozavala.billeterasegura.comprobante.ComprobanteService.Resultado;
import com.renzozavala.billeterasegura.comprobante.ComprobanteService.Verificacion;
import com.renzozavala.billeterasegura.comprobante.SelloDeComprobante;
import com.renzozavala.billeterasegura.cuenta.CuentaService;
import com.renzozavala.billeterasegura.transferencia.CrearTransferenciaRequest;
import com.renzozavala.billeterasegura.transferencia.EsperaService;
import com.renzozavala.billeterasegura.transferencia.TransferenciaService;
import com.renzozavala.billeterasegura.usuario.AuthService;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Ana le paga a Luis. Rosa es otra persona. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresDePrueba.class)
class ComprobanteTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    CuentaService cuentas;

    @Autowired
    AuthService usuarios;

    @Autowired
    TransferenciaService transferencias;

    @Autowired
    EsperaService espera;

    @Autowired
    ComprobanteService comprobantes;

    UUID usuarioAna;
    UUID usuarioLuis;
    UUID usuarioRosa;
    UUID envio;

    @BeforeEach
    void preparar() {
        usuarioAna = registrar("Ana");
        usuarioLuis = registrar("Luis");
        usuarioRosa = registrar("Rosa");
        UUID ana = cuentas.crear("Ana", usuarioAna).getId();
        UUID luis = cuentas.crear("Luis", usuarioLuis).getId();
        envio = transferencias.transferir(
                        UUID.randomUUID(), new CrearTransferenciaRequest(ana, luis, new BigDecimal("50"), "Pan"))
                .getId();
    }

    @Test
    void quienCobraVeQueElPagoEsRealYParaEl() {
        Verificacion resultado = comprobantes.verificar(codigo(), usuarioLuis);

        assertThat(resultado.resultado()).isEqualTo(Resultado.ES_PARA_TI);
        assertThat(resultado.monto()).isEqualByComparingTo("50");
        assertThat(resultado.de()).isEqualTo("Ana");
        assertThat(resultado.verificadoAntes()).isNull();
    }

    @Test
    void avisaSiLeMuestranElMismoComprobanteOtraVez() {
        String codigo = codigo();
        comprobantes.verificar(codigo, usuarioLuis);

        assertThat(comprobantes.verificar(codigo, usuarioLuis).verificadoAntes()).isNotNull();
    }

    @Test
    void unPagoRealDeOtraPersonaNoSirve() {
        String codigo = codigo();

        assertThat(comprobantes.verificar(codigo, usuarioRosa).resultado()).isEqualTo(Resultado.ES_PARA_OTRO);
        // Que otro lo mire no lo marca como verificado para quien cobra.
        assertThat(comprobantes.verificar(codigo, usuarioLuis).verificadoAntes()).isNull();
    }

    @Test
    void cambiarElMontoRompeElSello() {
        String[] partes = codigo().split("\\.");
        String datos = new String(Base64.getUrlDecoder().decode(partes[1]), StandardCharsets.UTF_8);
        String editados = datos.replace("|50.00|", "|500.00|");
        assertThat(editados).isNotEqualTo(datos);
        String falso = partes[0] + "."
                + Base64.getUrlEncoder().withoutPadding().encodeToString(editados.getBytes(StandardCharsets.UTF_8))
                + "." + partes[2];

        Verificacion resultado = comprobantes.verificar(falso, usuarioLuis);
        assertThat(resultado.resultado()).isEqualTo(Resultado.FALSO);
        assertThat(resultado.monto()).isNull();
    }

    @Test
    void unSelloHechoConOtraClaveEsFalso() {
        String datos = new String(Base64.getUrlDecoder().decode(codigo().split("\\.")[1]), StandardCharsets.UTF_8);
        String falso = new SelloDeComprobante("una-clave-inventada-por-el-estafador-123").sellar(datos);

        assertThat(comprobantes.verificar(falso, usuarioLuis).resultado()).isEqualTo(Resultado.FALSO);
    }

    @Test
    void cualquierOtroTextoEsFalsoYNoDaError() {
        for (String texto : List.of("hola", "BS1..", "BS1.%%%.%%%", "a.b.c.d", "https://estafa.example.com/pago")) {
            assertThat(comprobantes.verificar(texto, usuarioLuis).resultado()).isEqualTo(Resultado.FALSO);
        }
    }

    @Test
    void noHayComprobanteMientrasSePuedaDeshacer() {
        assertThatThrownBy(() -> comprobantes.crear(envio, usuarioAna)).hasMessageContaining("cuando el dinero llega");
        espera.deshacer(envio, usuarioAna);
        assertThatThrownBy(() -> comprobantes.crear(envio, usuarioAna)).hasMessageContaining("cuando el dinero llega");
    }

    @Test
    void unExtranoNoPuedePedirElComprobante() {
        espera.entregarYa(envio, usuarioAna);

        assertThatThrownBy(() -> comprobantes.crear(envio, usuarioRosa)).hasMessageContaining("No existe ese envío");
        assertThat(comprobantes.crear(envio, usuarioLuis)).startsWith("BS1.");
    }

    @Test
    void verificarPorLaApi() throws Exception {
        mvc.perform(post("/api/comprobantes/verificar")
                        .with(jwt().jwt(token -> token.subject(usuarioLuis.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"" + codigo() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultado").value("ES_PARA_TI"))
                .andExpect(jsonPath("$.monto").value(50.0));
        mvc.perform(post("/api/comprobantes/verificar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"hola\"}"))
                .andExpect(status().isUnauthorized());
    }

    private String codigo() {
        espera.entregarYa(envio, usuarioAna);
        return comprobantes.crear(envio, usuarioAna);
    }

    private UUID registrar(String nombre) {
        return usuarios.registrar(
                        nombre, UUID.randomUUID() + "@example.com", DatosDePrueba.celular(), "una-clave-de-prueba")
                .getId();
    }
}
