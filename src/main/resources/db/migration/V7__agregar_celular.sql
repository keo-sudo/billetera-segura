-- Vacio solo en usuarios registrados antes de este cambio.
ALTER TABLE usuarios ADD COLUMN celular VARCHAR(9);

ALTER TABLE usuarios ADD CONSTRAINT uq_usuarios_celular UNIQUE (celular);
ALTER TABLE usuarios ADD CONSTRAINT ck_usuarios_celular CHECK (celular ~ '^9[0-9]{8}$');