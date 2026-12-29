package com.renzozavala.billeterasegura;

import com.renzozavala.billeterasegura.error.SaldoInsuficienteException;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Como se suele programar un envio la primera vez: leer el saldo, restar y guardar.
 * Existe solo para compararlo en MilTransferenciasTest. La billetera nunca lo usa.
 */
class CodigoIngenuo {

    private final JdbcClient jdbc;
    private final TransactionTemplate transaccion;

    CodigoIngenuo(JdbcClient jdbc, TransactionTemplate transaccion) {
        this.jdbc = jdbc;
        this.transaccion = transaccion;
    }

    /** Usa una transaccion, y aun asi falla: entre leer y guardar, otro envio pudo cambiar el saldo. */
    UUID transferir(UUID origen, UUID destino, BigDecimal monto) {
        return transaccion.execute(estado -> {
            // Sin orden fijo, dos envios cruzados se traban y PostgreSQL corta uno. Que lo haga pronto.
            jdbc.sql("SET LOCAL deadlock_timeout = '50ms'").update();
            BigDecimal saldoOrigen = leerSaldo(origen);
            BigDecimal saldoDestino = leerSaldo(destino);
            if (saldoOrigen.compareTo(monto) < 0) {
                throw new SaldoInsuficienteException();
            }
            guardarSaldo(origen, saldoOrigen.subtract(monto));
            guardarSaldo(destino, saldoDestino.add(monto));
            return UUID.randomUUID();
        });
    }

    private BigDecimal leerSaldo(UUID cuenta) {
        return jdbc.sql("SELECT saldo FROM cuentas WHERE id = ?").param(cuenta).query(BigDecimal.class).single();
    }

    private void guardarSaldo(UUID cuenta, BigDecimal saldo) {
        jdbc.sql("UPDATE cuentas SET saldo = ? WHERE id = ?").param(saldo).param(cuenta).update();
    }
}
