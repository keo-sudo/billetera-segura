-- Recuerda que comprobantes ya verifico quien cobra, para avisarle si le muestran uno repetido
CREATE TABLE verificaciones (
    transferencia_id UUID        PRIMARY KEY REFERENCES transferencias (id),
    verificada_en    TIMESTAMPTZ NOT NULL
);
