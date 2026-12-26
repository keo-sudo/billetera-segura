package com.renzozavala.billeterasegura.cuenta;

import com.renzozavala.billeterasegura.error.SaldoInsuficienteException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Table(name = "cuentas")
public class Cuenta {

    @Id
    private UUID id;

    @Column(nullable = false, length = 100)
    private String titular;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal saldo;

    @Column(name = "creada_en", nullable = false)
    private Instant creadaEn;

    protected Cuenta() {
        // Lo necesita JPA
    }

    public Cuenta(String titular, BigDecimal saldoInicial) {
        this.id = UUID.randomUUID();
        this.titular = titular;
        this.saldo = saldoInicial;
        this.creadaEn = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public void retirar(BigDecimal monto) {
        if (saldo.compareTo(monto) < 0) {
            throw new SaldoInsuficienteException();
        }
        saldo = saldo.subtract(monto);
    }

    public void depositar(BigDecimal monto) {
        saldo = saldo.add(monto);
    }

    public UUID getId() {
        return id;
    }

    public String getTitular() {
        return titular;
    }

    public BigDecimal getSaldo() {
        return saldo;
    }

    public Instant getCreadaEn() {
        return creadaEn;
    }
}
