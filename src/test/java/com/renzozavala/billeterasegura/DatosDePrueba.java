package com.renzozavala.billeterasegura;

import java.util.concurrent.atomic.AtomicInteger;

final class DatosDePrueba {

    private static final AtomicInteger CONTADOR = new AtomicInteger();

    private DatosDePrueba() {
    }

    static String celular() {
        return "9%08d".formatted(CONTADOR.incrementAndGet());
    }
}