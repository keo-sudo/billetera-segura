CREATE TABLE usuarios (
    id              UUID         PRIMARY KEY,
    nombre          VARCHAR(100) NOT NULL,
    correo          VARCHAR(254) NOT NULL,
    contrasena_hash VARCHAR(100) NOT NULL,
    rol             VARCHAR(20)  NOT NULL,
    creado_en       TIMESTAMPTZ  NOT NULL,

    CONSTRAINT uq_usuarios_correo UNIQUE (correo),
    CONSTRAINT ck_usuarios_rol CHECK (rol IN ('CLIENTE', 'ANALISTA'))
);