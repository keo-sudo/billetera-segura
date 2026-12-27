-- Vacio solo en cuentas de demostracion o creadas antes del login: nadie puede usarlas desde la API.
ALTER TABLE cuentas ADD COLUMN usuario_id UUID REFERENCES usuarios (id);

ALTER TABLE cuentas ADD CONSTRAINT uq_cuentas_usuario UNIQUE (usuario_id);