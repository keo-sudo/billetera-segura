package com.renzozavala.billeterasegura.usuario;

import java.sql.Timestamp;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Permite anular un token antes de que venza. Sin esto, quien lo copie puede seguir usandolo
 * aunque la app ya este bloqueada. Se revisa en cada pedido.
 */
@Component
public class SesionesCerradas implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2TokenValidatorResult CERRADA = OAuth2TokenValidatorResult.failure(
            new OAuth2Error("invalid_token", "La sesion ya se cerro", null));

    private final JdbcClient jdbc;

    public SesionesCerradas(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt token) {
        // Un token sin id no se podria cerrar, asi que no se acepta.
        if (token.getId() == null) {
            return CERRADA;
        }
        boolean cerrada = jdbc.sql("SELECT EXISTS (SELECT 1 FROM sesiones_cerradas WHERE id = ?)")
                .param(UUID.fromString(token.getId()))
                .query(Boolean.class)
                .single();
        return cerrada ? CERRADA : OAuth2TokenValidatorResult.success();
    }

    /** Devuelve falso si otro pedido la cerro un instante antes. */
    boolean cerrar(Jwt token) {
        // Los vencidos ya no hacen falta. Se dejan 5 minutos por si los relojes no coinciden.
        jdbc.sql("DELETE FROM sesiones_cerradas WHERE vence_en < now() - INTERVAL '5 minutes'").update();
        return jdbc.sql("INSERT INTO sesiones_cerradas (id, vence_en) VALUES (?, ?) ON CONFLICT DO NOTHING")
                .params(UUID.fromString(token.getId()), Timestamp.from(token.getExpiresAt()))
                .update() == 1;
    }
}
