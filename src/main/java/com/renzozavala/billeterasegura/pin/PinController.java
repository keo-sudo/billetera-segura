package com.renzozavala.billeterasegura.pin;

import com.renzozavala.billeterasegura.usuario.AuthController.TokenResponse;
import com.renzozavala.billeterasegura.usuario.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pin")
@Tag(name = "PIN")
@SecurityRequirement(name = "token")
public class PinController {

    private static final String SEIS_DIGITOS = "[0-9]{6}";
    private static final String MENSAJE_PIN = "El PIN debe tener 6 números";

    public record ConfigurarRequest(
            @NotBlank(message = "La contraseña es obligatoria")
            @Size(max = 72, message = "La contraseña es demasiado larga")
            String contrasena,

            @NotNull(message = MENSAJE_PIN)
            @Pattern(regexp = SEIS_DIGITOS, message = MENSAJE_PIN)
            String pin,

            @NotNull(message = MENSAJE_PIN)
            @Pattern(regexp = SEIS_DIGITOS, message = MENSAJE_PIN)
            String pinEmergencia,

            @NotNull(message = "Elige el monto señuelo")
            @DecimalMin(value = "1.00", message = "El monto señuelo debe ser al menos S/ 1")
            @DecimalMax(value = "500.00", message = "El monto señuelo puede ser hasta S/ 500")
            @Digits(integer = 3, fraction = 2, message = "El monto admite hasta 2 decimales")
            BigDecimal montoSenuelo) {
    }

    public record EntrarRequest(
            @NotNull(message = MENSAJE_PIN)
            @Pattern(regexp = SEIS_DIGITOS, message = MENSAJE_PIN)
            String pin) {
    }

    public record RecuperarRequest(
            @NotBlank(message = "La contraseña es obligatoria")
            @Size(max = 72, message = "La contraseña es demasiado larga")
            String contrasena,

            @NotNull(message = MENSAJE_PIN)
            @Pattern(regexp = SEIS_DIGITOS, message = MENSAJE_PIN)
            String pin) {
    }

    // No dice nada de la emergencia ni del monto senuelo: el ladron podria leerlo.
    public record EstadoResponse(boolean configurado) {
    }

    private final PinService servicio;

    public PinController(PinService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Ver si ya tengo PIN")
    public EstadoResponse estado(@AuthenticationPrincipal Jwt token) {
        return new EstadoResponse(servicio.tienePin(usuario(token)));
    }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Crear o cambiar mis dos PIN")
    public void configurar(@Valid @RequestBody ConfigurarRequest datos, @AuthenticationPrincipal Jwt token) {
        servicio.configurar(
                usuario(token), datos.contrasena(), datos.pin(), datos.pinEmergencia(), datos.montoSenuelo());
    }

    @PostMapping("/entrar")
    @Operation(summary = "Abrir la app con mi PIN")
    public TokenResponse entrar(@Valid @RequestBody EntrarRequest datos, @AuthenticationPrincipal Jwt token) {
        String nuevo = servicio.entrar(usuario(token), datos.pin());
        return new TokenResponse(nuevo, AuthService.DURACION_TOKEN.toSeconds(), false);
    }

    @PostMapping("/recuperar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Recuperar el acceso completo a mi cuenta")
    public void recuperar(@Valid @RequestBody RecuperarRequest datos, @AuthenticationPrincipal Jwt token) {
        servicio.recuperar(usuario(token), datos.contrasena(), datos.pin());
    }

    private static UUID usuario(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
