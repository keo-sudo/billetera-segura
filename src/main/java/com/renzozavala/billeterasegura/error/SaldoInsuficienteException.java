package com.renzozavala.billeterasegura.error;

public class SaldoInsuficienteException extends RuntimeException {

    public SaldoInsuficienteException() {
        super("El saldo no alcanza para esta transferencia");
    }
}
