package com.renzozavala.billeterasegura.transferencia;

public enum EstadoTransferencia {
    COMPLETADA,
    /** Todavia no llega: se puede deshacer. */
    EN_ESPERA,
    DESHECHA,
    /** La marco el antifraude: espera una revision. */
    RETENIDA,
    RECHAZADA
}
