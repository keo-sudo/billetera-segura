package com.renzozavala.billeterasegura.demo;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Cada demo esta aislada: sus cuentas no ven ni le envian dinero a nadie de afuera. */
@Component
public class GruposDemo {

    private final JdbcClient jdbc;

    public GruposDemo(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Verdadero si los dos son de la misma demo, o si ninguno es de una demo. */
    public boolean sePuedenVer(UUID unUsuario, UUID otroUsuario) {
        // Las cuentas de prueba no tienen dueno.
        return unUsuario == null || otroUsuario == null || demoDe(unUsuario).equals(demoDe(otroUsuario));
    }

    private Optional<UUID> demoDe(UUID usuarioId) {
        return jdbc.sql("SELECT demo_id FROM demo_usuarios WHERE usuario_id = ?")
                .param(usuarioId)
                .query(UUID.class)
                .optional();
    }
}
