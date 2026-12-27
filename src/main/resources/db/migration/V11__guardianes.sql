CREATE TABLE guardianes (
    -- Cada persona tiene como maximo un guardian
    protegido_id UUID        PRIMARY KEY REFERENCES usuarios (id),
    guardian_id  UUID        NOT NULL REFERENCES usuarios (id),
    aceptado     BOOLEAN     NOT NULL,
    creado_en    TIMESTAMPTZ NOT NULL,
    -- Se llena al pedir quitarlo: sigue cuidando hasta esa hora
    termina_en   TIMESTAMPTZ,

    CONSTRAINT ck_guardianes_distintos CHECK (protegido_id <> guardian_id)
);

CREATE INDEX ix_guardianes_guardian ON guardianes (guardian_id);

-- Quien aprobo o rechazo un envio retenido. Vacio si nadie respondio a tiempo.
ALTER TABLE transferencias ADD COLUMN revisada_por UUID REFERENCES usuarios (id);
