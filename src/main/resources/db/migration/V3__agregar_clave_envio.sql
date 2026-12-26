ALTER TABLE transferencias ADD COLUMN clave_envio UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE transferencias ALTER COLUMN clave_envio DROP DEFAULT;

ALTER TABLE transferencias
    ADD CONSTRAINT uq_transferencias_clave_envio UNIQUE (cuenta_origen_id, clave_envio);