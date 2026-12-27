package com.renzozavala.billeterasegura.transferencia;

public enum EstadoTransferencia {
    COMPLETADA,
    /** Va a alguien nuevo: todavia se puede deshacer. */
    EN_ESPERA,
    DESHECHA,
    /** La marco el antifraude: espera una revision. */
    RETENIDA,
    RECHAZADA
}
