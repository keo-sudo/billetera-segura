ALTER TABLE transferencias DROP CONSTRAINT ck_transferencias_estado;
ALTER TABLE transferencias ADD CONSTRAINT ck_transferencias_estado
    CHECK (estado IN ('COMPLETADA', 'EN_ESPERA', 'DESHECHA', 'RETENIDA', 'RECHAZADA'));

ALTER TABLE transferencias ADD COLUMN llega_en TIMESTAMPTZ;
ALTER TABLE transferencias ADD CONSTRAINT ck_transferencias_espera_con_hora
    CHECK (estado <> 'EN_ESPERA' OR llega_en IS NOT NULL);

CREATE INDEX ix_transferencias_en_espera ON transferencias (llega_en) WHERE estado = 'EN_ESPERA';