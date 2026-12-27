package com.renzozavala.billeterasegura.usuario;

import com.renzozavala.billeterasegura.proteccion.LimiteDeIntentos;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    static final Duration DURACION_TOKEN = Duration.ofMinutes(30);

    private final UsuarioRepository usuarios;
    private final PasswordEncoder codificador;
    private final JwtEncoder tokens;
    private final LimiteDeIntentos limites;
    private final String hashDeRelleno;

    public AuthService(
            UsuarioRepository usuarios, PasswordEncoder codificador, JwtEncoder tokens, LimiteDeIntentos limites) {
        this.usuarios = usuarios;
        this.codificador = codificador;
        this.tokens = tokens;
        this.limites = limites;
        this.hashDeRelleno = codificador.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public Usuario registrar(String nombre, String correo, String celular, String contrasena) {
        // BCrypt solo admite 72 bytes, y una letra con tilde ocupa mas de uno.
        if (contrasena.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña es demasiado larga");
        }
        String correoLimpio = limpiar(correo);
        if (usuarios.existsByCorreo(correoLimpio)) {
            throw repetido("Ese correo ya está registrado");
        }
        if (usuarios.existsByCelular(celular)) {
            throw repetido("Ese celular ya está registrado");
        }
        try {
            return usuarios.saveAndFlush(
                    new Usuario(nombre.strip(), correoLimpio, celular, codificador.encode(contrasena)));
        } catch (DataIntegrityViolationException e) {
            // Dos registros iguales a la vez: la base solo acepta uno.
            throw repetido("Ese correo o celular ya está registrado");
        }
    }

    @Transactional(readOnly = true)
    public String entrar(String correo, String contrasena) {
        String correoLimpio = limpiar(correo);
        // Protege cada correo aunque los intentos vengan de muchas direcciones. Cuenta igual si no existe.
        String claveLimite = "login-correo:" + correoLimpio;
        limites.registrar(claveLimite, 8, Duration.ofMinutes(15));

        Optional<Usuario> usuario = usuarios.findByCorreo(correoLimpio);
        // Aunque el correo no exista se compara igual, para no revelarlo por el tiempo de respuesta.
        String hash = usuario.map(Usuario::getContrasenaHash).orElse(hashDeRelleno);
        boolean coincide = codificador.matches(contrasena, hash);
        if (usuario.isEmpty() || !coincide) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Correo o contraseña incorrectos");
        }
        limites.olvidar(claveLimite);
        return crearToken(usuario.get());
    }

    @Transactional(readOnly = true)
    public Usuario buscar(UUID id) {
        return usuarios.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "El usuario ya no existe"));
    }

    private String crearToken(Usuario usuario) {
        Instant ahora = Instant.now();
        JwtClaimsSet datos = JwtClaimsSet.builder()
                .issuer("billetera-segura")
                .subject(usuario.getId().toString())
                .claim("rol", usuario.getRol().name())
                .issuedAt(ahora)
                .expiresAt(ahora.plus(DURACION_TOKEN))
                .build();
        JwsHeader firma = JwsHeader.with(MacAlgorithm.HS256).build();
        return tokens.encode(JwtEncoderParameters.from(firma, datos)).getTokenValue();
    }

    private static String limpiar(String correo) {
        return correo.strip().toLowerCase(Locale.ROOT);
    }

    private static ResponseStatusException repetido(String mensaje) {
        return new ResponseStatusException(HttpStatus.CONFLICT, mensaje);
    }
}