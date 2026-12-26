package com.renzozavala.billeterasegura.error;

public class MismaCuentaException extends RuntimeException {

    public MismaCuentaException() {
        super("La cuenta de origen y la de destino deben ser distintas");
    }
}
