package com.renzozavala.billeterasegura.cuenta;

import com.renzozavala.billeterasegura.usuario.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Pattern;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cuentas")
@Tag(name = "Cuentas")
@SecurityRequirement(name = "token")
public class CuentaController {

    private final CuentaService servicio;
    private final AuthService usuarios;

    public CuentaController(CuentaService servicio, AuthService usuarios) {
        this.servicio = servicio;
        this.usuarios = usuarios;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear mi cuenta con S/ 1000 ficticios")
    public ResponseEntity<CuentaResponse> crear(@AuthenticationPrincipal Jwt token) {
        UUID usuarioId = UUID.fromString(token.getSubject());
        String titular = usuarios.buscar(usuarioId).getNombre();
        CuentaResponse cuenta = CuentaResponse.de(servicio.crear(titular, usuarioId));
        return ResponseEntity.created(URI.create("/api/cuentas/" + cuenta.id())).body(cuenta);
    }

    @GetMapping("/mia")
    @Operation(summary = "Ver mi cuenta y mi saldo")
    public CuentaResponse mia(@AuthenticationPrincipal Jwt token) {
        return CuentaResponse.de(servicio.buscarDeUsuario(UUID.fromString(token.getSubject())));
    }

    @GetMapping("/por-celular/{celular}")
    @Operation(summary = "Ver a quien le voy a enviar")
    public DestinatarioResponse porCelular(@PathVariable @Pattern(regexp = "9[0-9]{8}") String celular) {
        return DestinatarioResponse.de(servicio.buscarPorCelular(celular));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Ver una cuenta mia por su id")
    public CuentaResponse ver(@PathVariable UUID id, @AuthenticationPrincipal Jwt token) {
        servicio.comprobarDueno(id, UUID.fromString(token.getSubject()));
        return CuentaResponse.de(servicio.buscar(id));
    }
}