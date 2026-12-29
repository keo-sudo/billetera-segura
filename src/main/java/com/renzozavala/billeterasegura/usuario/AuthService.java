package com.renzozavala.billeterasegura.usuario;

import com.renzozavala.billeterasegura.pin.PinRepository;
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
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    public static final Duration DURACION_TOKEN = Duration.ofMinutes(30);

    /** Marca el token de quien puso su contrasena pero todavia no su PIN. */
    static final String PIN_PENDIENTE = "pin_pendiente";

    public record Sesion(String token, boolean pidePin) {
    }

    private final UsuarioRepository usuarios;
    private final PasswordEncoder codificador;
    private final JwtEncoder tokens;
    private final LimiteDeIntentos limites;
    private final PinRepository pines;
    private final SesionesCerradas cerradas;
    private final String hashDeRelleno;

    public AuthService(
            UsuarioRepository usuarios,
            PasswordEncoder codificador,
            JwtEncoder tokens,
            LimiteDeIntentos limites,
            PinRepository pines,
            SesionesCerradas cerradas) {
        this.usuarios = usuarios;
        this.codificador = codificador;
        this.tokens = tokens;
        this.limites = limites;
        this.pines = pines;
        this.cerradas = cerradas;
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
    public Sesion entrar(String correo, String contrasena) {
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
        boolean pidePin = pines.existsById(usuario.get().getId());
        return new Sesion(crearToken(usuario.get(), pidePin, nuevoVencimiento()), pidePin);
    }

    @Transactional(readOnly = true)
    public Usuario buscar(UUID id) {
        return usuarios.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "El usuario ya no existe"));
    }

    @Transactional(readOnly = true)
    public boolean contrasenaCorrecta(UUID id, String contrasena) {
        return codificador.matches(contrasena, buscar(id).getContrasenaHash());
    }

    /** El token es igual con cualquiera de los dos PIN: no dice cual se uso. */
    @Transactional(readOnly = true)
    public String tokenConPin(UUID id) {
        return crearToken(buscar(id), false, nuevoVencimiento());
    }

    /** Anula el token y entrega otro que solo sirve para poner el PIN. Vence a la misma hora: bloquear no alarga nada. */
    @Transactional
    public String bloquear(Jwt token) {
        UUID id = UUID.fromString(token.getSubject());
        if (!pines.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Primero crea tu PIN");
        }
        if (!cerradas.cerrar(token)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "La sesión ya se cerró");
        }
        return crearToken(buscar(id), true, token.getExpiresAt());
    }

    @Transactional
    public void salir(Jwt token) {
        cerradas.cerrar(token);
    }

    private static Instant nuevoVencimiento() {
        return Instant.now().plus(DURACION_TOKEN);
    }

    private String crearToken(Usuario usuario, boolean pinPendiente, Instant venceEn) {
        JwtClaimsSet.Builder datos = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString())
                .issuer("billetera-segura")
                .subject(usuario.getId().toString())
                .claim("rol", usuario.getRol().name())
                .issuedAt(Instant.now())
                .expiresAt(venceEn);
        if (pinPendiente) {
            datos.claim(PIN_PENDIENTE, true);
        }
        JwsHeader firma = JwsHeader.with(MacAlgorithm.HS256).build();
        return tokens.encode(JwtEncoderParameters.from(firma, datos.build())).getTokenValue();
    }

    private static String limpiar(String correo) {
        return correo.strip().toLowerCase(Locale.ROOT);
    }

    private static ResponseStatusException repetido(String mensaje) {
        return new ResponseStatusException(HttpStatus.CONFLICT, mensaje);
    }
}