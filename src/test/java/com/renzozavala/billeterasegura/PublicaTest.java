package com.renzozavala.billeterasegura;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/** Enciende un servidor de verdad con la configuracion de internet y lo mira desde afuera. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "app.web.origen=https://mi-web.example")
@ActiveProfiles("publica")
@Import(PostgresDePrueba.class)
class PublicaTest {

    @Value("${local.server.port}")
    int puerto;

    final HttpClient cliente = HttpClient.newHttpClient();

    @Test
    void noMuestraDocumentacionNiDetalles() throws Exception {
        for (String ruta : new String[] {"/api-docs", "/v3/api-docs", "/swagger-ui/index.html"}) {
            assertThat(enviar(pedido(ruta)).statusCode()).as(ruta).isGreaterThanOrEqualTo(400);
        }

        String salud = enviar(pedido("/actuator/health")).body();
        assertThat(salud).contains("UP").doesNotContain("components", "PostgreSQL");
    }

    @Test
    void noPermiteCrearCuentas() throws Exception {
        String json = """
                {"nombre":"Alguien Real","correo":"real@example.com","celular":"987654321","contrasena":"una-clave-larga"}
                """;

        assertThat(enviar(conJson("/api/auth/registro", json)).statusCode()).isEqualTo(403);
    }

    @Test
    void soloNuestraWebPuedeLlamarALaApi() throws Exception {
        var nuestra = enviar(pedido("/api/demo").header("Origin", "https://mi-web.example"));
        assertThat(nuestra.statusCode()).isEqualTo(200);
        assertThat(nuestra.headers().firstValue("Access-Control-Allow-Origin")).contains("https://mi-web.example");

        assertThat(enviar(pedido("/api/demo").header("Origin", "https://otra.example")).statusCode()).isEqualTo(403);
    }

    @Test
    void cuentaLosIntentosPorVisitanteAunqueFalsifiqueSuIp() throws Exception {
        for (int i = 0; i < 10; i++) {
            assertThat(entrar(i, "203.0.113.1")).isEqualTo(401);
        }

        // Cambia X-Forwarded-For en cada intento, pero la IP que vale es la de Cloudflare.
        assertThat(entrar(10, "203.0.113.1")).isEqualTo(429);
        assertThat(entrar(11, "203.0.113.2")).isEqualTo(401);
    }

    private int entrar(int intento, String ip) throws Exception {
        String json = """
                {"correo":"nadie%d@example.com","contrasena":"clave-incorrecta"}
                """.formatted(intento);
        return enviar(conJson("/api/auth/login", json)
                .header("CF-Connecting-IP", ip)
                .header("X-Forwarded-For", "198.51.100." + intento)).statusCode();
    }

    private HttpRequest.Builder pedido(String ruta) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta));
    }

    private HttpRequest.Builder conJson(String ruta, String json) {
        return pedido(ruta).header("Content-Type", "application/json").POST(BodyPublishers.ofString(json));
    }

    private HttpResponse<String> enviar(HttpRequest.Builder pedido) throws Exception {
        return cliente.send(pedido.build(), BodyHandlers.ofString());
    }
}
