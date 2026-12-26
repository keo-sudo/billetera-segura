CREATE TABLE cuentas (
    id        UUID           PRIMARY KEY DEFAULT gen_random_uuid(),
    titular   VARCHAR(100)   NOT NULL,
    saldo     NUMERIC(14, 2) NOT NULL DEFAULT 0,
    creada_en TIMESTAMPTZ    NOT NULL DEFAULT now(),

    -- Ultima defensa: aunque el codigo falle, la base rechaza un saldo negativo.
    CONSTRAINT ck_cuentas_saldo_no_negativo CHECK (saldo >= 0)
);
