package com.renzozavala.billeterasegura.usuario;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {

    Optional<Usuario> findByCorreo(String correo);

    Optional<Usuario> findByCelular(String celular);

    boolean existsByCorreo(String correo);

    boolean existsByCelular(String celular);
}