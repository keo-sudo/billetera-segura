package com.renzozavala.billeterasegura.demo;

import com.renzozavala.billeterasegura.demo.DemoService.DatosDeLaDemo;
import com.renzozavala.billeterasegura.proteccion.LimiteDeIntentos;
import com.renzozavala.billeterasegura.usuario.AuthController.TokenResponse;
import com.renzozavala.billeterasegura.usuario.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/demo")
@Tag(name = "Demo")
public class DemoController {

    public record EstadoResponse(boolean registroAbierto) {
    }

    private final DemoService demos;
    private final LimiteDeIntentos limites;
    private final boolean registroAbierto;

    public DemoController(
            DemoService demos,
            LimiteDeIntentos limites,
            @Value("${app.registro.abierto}") boolean registroAbierto) {
        this.demos = demos;
        this.limites = limites;
        this.registroAbierto = registroAbierto;
    }

    @GetMapping
    @Operation(summary = "Saber si se permite crear cuentas o solo usar la demo")
    public EstadoResponse estado() {
        return new EstadoResponse(registroAbierto);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Probar sin registrarme")
    public TokenResponse crear(HttpServletRequest pedido) {
        limites.registrar("demo-ip:" + pedido.getRemoteAddr(), 10, Duration.ofHours(1));
        return new TokenResponse(demos.crear(), AuthService.DURACION_TOKEN.toSeconds(), false);
    }

    @GetMapping("/mia")
    @SecurityRequirement(name = "token")
    @Operation(summary = "Ver los datos de mi demo para hacer los retos")
    public DatosDeLaDemo mia(@AuthenticationPrincipal Jwt token) {
        return demos.datosDe(UUID.fromString(token.getSubject()));
    }
}
