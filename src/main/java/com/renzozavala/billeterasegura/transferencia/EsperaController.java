package com.renzozavala.billeterasegura.transferencia;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Transferencias")
@SecurityRequirement(name = "token")
public class EsperaController {

    private final EsperaService servicio;

    public EsperaController(EsperaService servicio) {
        this.servicio = servicio;
    }

    @PostMapping("/api/transferencias/{id}/deshacer")
    @Operation(summary = "Deshacer un envío que todavía no llega")
    public TransferenciaResponse deshacer(@PathVariable UUID id, @AuthenticationPrincipal Jwt token) {
        return TransferenciaResponse.de(servicio.deshacer(id, UUID.fromString(token.getSubject())));
    }

    @PostMapping("/api/transferencias/{id}/entregar")
    @Operation(summary = "Entregar ya un envío que está en espera")
    public TransferenciaResponse entregar(@PathVariable UUID id, @AuthenticationPrincipal Jwt token) {
        return TransferenciaResponse.de(servicio.entregarYa(id, UUID.fromString(token.getSubject())));
    }
}