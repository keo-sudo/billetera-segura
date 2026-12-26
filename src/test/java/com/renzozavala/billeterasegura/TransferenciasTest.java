package com.renzozavala.billeterasegura;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.renzozavala.billeterasegura.cuenta.Cuenta;
import com.renzozavala.billeterasegura.cuenta.CuentaService;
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

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresDePrueba.class)
class TransferenciasTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    CuentaService cuentas;

    UUID ana;
    UUID luis;

    @BeforeEach
    void crearCuentas() {
        ana = cuentas.crear("Ana").getId();
        luis = cuentas.crear("Luis").getId();
    }

    @Test
    void creaUnaCuentaConMilSolesFicticios() throws Exception {
        mvc.perform(post("/api/cuentas").contentType(MediaType.APPLICATION_JSON).content("{\"titular\":\"Rosa\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.titular").value("Rosa"))
                .andExpect(jsonPath("$.saldo").value(1000.00));
    }

    @Test
    void noCreaUnaCuentaSinTitular() throws Exception {
        mvc.perform(post("/api/cuentas").contentType(MediaType.APPLICATION_JSON).content("{\"titular\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.titular").value("El titular es obligatorio"));
    }

    @Test
    void transfiereCincuentaSolesYAmbosSaldosCuadran() throws Exception {
        transferir(ana, luis, "50.00").andExpect(status().isCreated());

        comprobarSaldos("950.00", "1050.00");
    }

    @Test
    void permiteEnviarTodoElSaldo() throws Exception {
        transferir(ana, luis, "1000.00").andExpect(status().isCreated());

        comprobarSaldos("0.00", "2000.00");
    }

    @Test
    void rechazaUnEnvioMayorAlSaldoSinMoverDinero() throws Exception {
        transferir(ana, luis, "1000.01").andExpect(status().isUnprocessableContent());

        comprobarSaldos("1000.00", "1000.00");
        mvc.perform(get("/api/cuentas/{id}/movimientos", ana)).andExpect(jsonPath("$", hasSize(0)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-50", "10.001"})
    void rechazaMontosInvalidos(String monto) throws Exception {
        transferir(ana, luis, monto)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.monto").exists());

        comprobarSaldos("1000.00", "1000.00");
    }

    @Test
    void rechazaEnviarseASiMismo() throws Exception {
        transferir(ana, ana, "10").andExpect(status().isBadRequest());
    }

    @Test
    void rechazaUnaCuentaQueNoExiste() throws Exception {
        transferir(ana, UUID.randomUUID(), "10").andExpect(status().isNotFound());

        comprobarSaldos("1000.00", "1000.00");
    }

    @Test
    void elHistorialMuestraElMovimientoDesdeCadaCuenta() throws Exception {
        transferir(ana, luis, "50.00");
        transferir(luis, ana, "20.00");

        mvc.perform(get("/api/cuentas/{id}/movimientos", ana))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].tipo").value("RECIBIDA"))
                .andExpect(jsonPath("$[0].monto").value(20.00))
                .andExpect(jsonPath("$[1].tipo").value("ENVIADA"))
                .andExpect(jsonPath("$[1].contraparte").value("Luis"));

        mvc.perform(get("/api/cuentas/{id}/movimientos", luis).param("tamano", "1"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].tipo").value("ENVIADA"));
    }

    private ResultActions transferir(UUID origen, UUID destino, String monto) throws Exception {
        String json = """
                {"cuentaOrigenId":"%s","cuentaDestinoId":"%s","monto":%s,"concepto":"Prueba"}
                """.formatted(origen, destino, monto);
                return mvc.perform(post("/api/transferencias").header("Idempotency-Key", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private void comprobarSaldos(String saldoAna, String saldoLuis) {
        Cuenta cuentaAna = cuentas.buscar(ana);
        Cuenta cuentaLuis = cuentas.buscar(luis);
        assertThat(cuentaAna.getSaldo()).isEqualByComparingTo(saldoAna);
        assertThat(cuentaLuis.getSaldo()).isEqualByComparingTo(saldoLuis);
    }
}
