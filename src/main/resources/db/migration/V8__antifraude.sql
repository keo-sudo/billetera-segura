ALTER TABLE transferencias ADD COLUMN estado VARCHAR(12) NOT NULL DEFAULT 'COMPLETADA';
ALTER TABLE transferencias ALTER COLUMN estado DROP DEFAULT;
ALTER TABLE transferencias ADD CONSTRAINT ck_transferencias_estado
    CHECK (estado IN ('COMPLETADA', 'RETENIDA', 'RECHAZADA'));

CREATE INDEX ix_transferencias_retenidas ON transferencias (creada_en) WHERE estado = 'RETENIDA';

-- Un envio rechazado tiene dos lineas en la misma cuenta: la salida y la devolucion.
ALTER TABLE asientos ADD COLUMN tipo VARCHAR(15);
UPDATE asientos SET tipo = CASE
    WHEN transferencia_id IS NULL THEN 'SALDO_INICIAL'
    WHEN monto < 0 THEN 'SALIDA'
    ELSE 'ENTRADA'
END;
ALTER TABLE asientos ALTER COLUMN tipo SET NOT NULL;
ALTER TABLE asientos ADD CONSTRAINT ck_asientos_tipo
    CHECK (tipo IN ('SALDO_INICIAL', 'SALIDA', 'ENTRADA', 'DEVOLUCION'));
ALTER TABLE asientos DROP CONSTRAINT uq_asientos_transferencia_cuenta;
ALTER TABLE asientos ADD CONSTRAINT uq_asientos_transferencia_cuenta_tipo
    UNIQUE (transferencia_id, cuenta_id, tipo);

CREATE TABLE evaluaciones_riesgo (
    id               UUID        PRIMARY KEY,
    transferencia_id UUID        NOT NULL REFERENCES transferencias (id),
    origen           VARCHAR(20) NOT NULL,
    version          VARCHAR(20) NOT NULL,
    puntaje          INTEGER     NOT NULL,
    creada_en        TIMESTAMPTZ NOT NULL,

    CONSTRAINT ck_evaluaciones_puntaje CHECK (puntaje BETWEEN 0 AND 100),
    CONSTRAINT uq_evaluaciones_transferencia_origen UNIQUE (transferencia_id, origen)
);

CREATE TABLE motivos_riesgo (
    evaluacion_id UUID         NOT NULL REFERENCES evaluaciones_riesgo (id),
    orden         INTEGER      NOT NULL,
    codigo        VARCHAR(30)  NOT NULL,
    puntos        INTEGER      NOT NULL,
    detalle       VARCHAR(200) NOT NULL,

    PRIMARY KEY (evaluacion_id, orden)
);
