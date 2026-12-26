CREATE TABLE transferencias (
    id                UUID           PRIMARY KEY,
    cuenta_origen_id  UUID           NOT NULL REFERENCES cuentas (id),
    cuenta_destino_id UUID           NOT NULL REFERENCES cuentas (id),
    monto             NUMERIC(14, 2) NOT NULL,
    concepto          VARCHAR(140),
    creada_en         TIMESTAMPTZ    NOT NULL,

    CONSTRAINT ck_transferencias_monto_positivo CHECK (monto > 0),
    CONSTRAINT ck_transferencias_cuentas_distintas CHECK (cuenta_origen_id <> cuenta_destino_id)
);

-- El historial busca por cuenta y ordena por fecha.
CREATE INDEX ix_transferencias_origen ON transferencias (cuenta_origen_id, creada_en DESC);
CREATE INDEX ix_transferencias_destino ON transferencias (cuenta_destino_id, creada_en DESC);
