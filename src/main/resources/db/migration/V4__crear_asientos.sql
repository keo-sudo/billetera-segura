CREATE TABLE asientos (
    id               UUID           PRIMARY KEY DEFAULT gen_random_uuid(),
    cuenta_id        UUID           NOT NULL REFERENCES cuentas (id),
    -- Vacio solo en el saldo inicial de la cuenta
    transferencia_id UUID           REFERENCES transferencias (id),
    monto            NUMERIC(14, 2) NOT NULL,
    creado_en        TIMESTAMPTZ    NOT NULL,

    CONSTRAINT ck_asientos_monto_no_cero CHECK (monto <> 0),
    CONSTRAINT uq_asientos_transferencia_cuenta UNIQUE (transferencia_id, cuenta_id)
);

CREATE INDEX ix_asientos_cuenta ON asientos (cuenta_id);

INSERT INTO asientos (cuenta_id, monto, creado_en)
SELECT id, 1000.00, creada_en FROM cuentas;

INSERT INTO asientos (cuenta_id, transferencia_id, monto, creado_en)
SELECT cuenta_origen_id, id, -monto, creada_en FROM transferencias;

INSERT INTO asientos (cuenta_id, transferencia_id, monto, creado_en)
SELECT cuenta_destino_id, id, monto, creada_en FROM transferencias;