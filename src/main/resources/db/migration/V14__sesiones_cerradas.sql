-- Un token firmado sirve hasta que vence. Los que se cierran antes se anotan aqui y dejan de servir.
CREATE TABLE sesiones_cerradas (
    id       UUID        PRIMARY KEY,
    vence_en TIMESTAMPTZ NOT NULL
);

CREATE INDEX ix_sesiones_cerradas_vence ON sesiones_cerradas (vence_en);
