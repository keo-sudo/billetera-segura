package com.renzozavala.billeterasegura;

import static org.assertj.core.api.Assertions.assertThat;

import com.renzozavala.billeterasegura.cuenta.CuentaService;
import com.renzozavala.billeterasegura.transferencia.CrearTransferenciaRequest;
import com.renzozavala.billeterasegura.transferencia.TransferenciaService;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

// Sin retenciones ni esperas: aqui se prueba solo el libro.
@SpringBootTest(properties = {"app.antifraude.umbral=101", "app.espera.monto-minimo=1000000"})
@AutoConfigureMockMvc
@Import(PostgresDePrueba.class)
class LibroTest {

    @Autowired
    CuentaService cuentas;

    @Autowired
    TransferenciaService transferencias;

    @Autowired
    JdbcTemplate jdbc;

    UUID envio;

    @BeforeEach
    void enviarCincuentaSoles() {
        UUID ana = cuentas.crear("Ana").getId();
        UUID luis = cuentas.crear("Luis").getId();
        var datos = new CrearTransferenciaRequest(ana, luis, new BigDecimal("50.00"), "Prueba");
        envio = transferencias.transferir(UUID.randomUUID(), datos).getId();
    }

    @Test
    void cadaEnvioAnotaUnaSalidaYUnaEntrada() {
        List<BigDecimal> montos = jdbc.queryForList(
                "SELECT monto FROM asientos WHERE transferencia_id = ? ORDER BY monto", BigDecimal.class, envio);

        assertThat(montos).containsExactly(new BigDecimal("-50.00"), new BigDecimal("50.00"));
    }

    @Test
    void elSaldoDeCadaCuentaCoincideConElLibro() {
        Integer descuadradas = jdbc.queryForObject(
                """
                SELECT count(*) FROM cuentas c
                WHERE c.saldo <> (SELECT coalesce(sum(a.monto), 0) FROM asientos a WHERE a.cuenta_id = c.id)
                """,
                Integer.class);

        assertThat(descuadradas).isZero();
    }
}