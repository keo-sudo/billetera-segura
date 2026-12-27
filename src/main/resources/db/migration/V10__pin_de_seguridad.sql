CREATE TABLE pines (
    usuario_id        UUID           PRIMARY KEY REFERENCES usuarios (id),
    pin_hash          VARCHAR(100)   NOT NULL,
    emergencia_hash   VARCHAR(100)   NOT NULL,
    -- Lo que se muestra y se puede gastar en modo emergencia
    monto_senuelo     NUMERIC(14, 2) NOT NULL,
    -- Vacios cuando no hay emergencia
    emergencia_desde  TIMESTAMPTZ,
    senuelo_inicial   NUMERIC(14, 2),

    CONSTRAINT ck_pines_senuelo_positivo CHECK (monto_senuelo > 0),
    CONSTRAINT ck_pines_emergencia_completa
        CHECK ((emergencia_desde IS NULL) = (senuelo_inicial IS NULL))
);
