package com.renzozavala.billeterasegura.usuario;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Usuarios")
public class AuthController {

    public record RegistroRequest(
            @NotBlank(message = "El nombre es obligatorio")
            @Size(max = 100, message = "El nombre admite hasta 100 caracteres")
            String nombre,

            @NotBlank(message = "El correo es obligatorio")
            @Email(message = "El correo no es válido")
            @Size(max = 254, message = "El correo es demasiado largo")
            String correo,

            @NotNull(message = "El celular es obligatorio")
            @Pattern(regexp = "9[0-9]{8}", message = "El celular debe tener 9 dígitos y empezar con 9")
            String celular,

            @NotBlank(message = "La contraseña es obligatoria")
            @Size(min = 10, max = 72, message = "La contraseña debe tener entre 10 y 72 caracteres")
            String contrasena) {
    }

    public record LoginRequest(
            @NotBlank(message = "El correo es obligatorio")
            @Size(max = 254, message = "El correo es demasiado largo")
            String correo,

            @NotBlank(message = "La contraseña es obligatoria")
            @Size(max = 72, message = "La contraseña es demasiado larga")
            String contrasena) {
    }

    public record TokenResponse(String token, long segundosDeVida, boolean pidePin) {
    }

    // No incluye el hash de la contrasena: nunca debe salir de la app.
    public record UsuarioResponse(UUID id, String nombre, String correo, String celular, Usuario.Rol rol) {

        static UsuarioResponse de(Usuario u) {
            return new UsuarioResponse(u.getId(), u.getNombre(), u.getCorreo(), u.getCelular(), u.getRol());
        }
    }

    private final AuthService servicio;
    private final boolean registroAbierto;

    public AuthController(AuthService servicio, @Value("${app.registro.abierto}") boolean registroAbierto) {
        this.servicio = servicio;
        this.registroAbierto = registroAbierto;
    }

    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrarse")
    public UsuarioResponse registrar(@Valid @RequestBody RegistroRequest datos) {
        // La version publica solo tiene demo: asi no guarda datos reales de nadie.
        if (!registroAbierto) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Aquí solo puedes usar la demo");
        }
        return UsuarioResponse.de(
                servicio.registrar(datos.nombre(), datos.correo(), datos.celular(), datos.contrasena()));
    }

    @PostMapping("/login")
    @Operation(summary = "Entrar y recibir un token")
    public TokenResponse entrar(@Valid @RequestBody LoginRequest datos) {
        AuthService.Sesion sesion = servicio.entrar(datos.correo(), datos.contrasena());
        return new TokenResponse(sesion.token(), AuthService.DURACION_TOKEN.toSeconds(), sesion.pidePin());
    }

    @PostMapping("/bloquear")
    @SecurityRequirement(name = "token")
    @Operation(summary = "Bloquear la app hasta poner el PIN")
    public TokenResponse bloquear(@AuthenticationPrincipal Jwt token) {
        String nuevo = servicio.bloquear(token);
        long segundos = Math.max(0, Duration.between(Instant.now(), token.getExpiresAt()).toSeconds());
        return new TokenResponse(nuevo, segundos, true);
    }

    @PostMapping("/salir")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @SecurityRequirement(name = "token")
    @Operation(summary = "Cerrar mi sesión")
    public void salir(@AuthenticationPrincipal Jwt token) {
        servicio.salir(token);
    }

    @GetMapping("/yo")
    @SecurityRequirement(name = "token")
    @Operation(summary = "Ver mis datos")
    public UsuarioResponse yo(@AuthenticationPrincipal Jwt token) {
        return UsuarioResponse.de(servicio.buscar(UUID.fromString(token.getSubject())));
    }
}