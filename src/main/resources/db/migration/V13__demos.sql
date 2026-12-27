-- Cada visitante recibe su propio grupo de cuentas ficticias, que se borra a las 24 horas
CREATE TABLE demos (
    id           UUID        PRIMARY KEY,
    visitante_id UUID        NOT NULL UNIQUE REFERENCES usuarios (id),
    -- El pago que el visitante recibe y verifica en uno de los retos
    pago_id      UUID        NOT NULL REFERENCES transferencias (id),
    creada_en    TIMESTAMPTZ NOT NULL
);

CREATE INDEX ix_demos_creada_en ON demos (creada_en);

CREATE TABLE demo_usuarios (
    usuario_id UUID PRIMARY KEY REFERENCES usuarios (id),
    demo_id    UUID NOT NULL REFERENCES demos (id) DEFERRABLE INITIALLY DEFERRED
);

CREATE INDEX ix_demo_usuarios_demo ON demo_usuarios (demo_id);
