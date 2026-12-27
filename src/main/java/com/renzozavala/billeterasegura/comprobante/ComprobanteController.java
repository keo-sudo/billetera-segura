package com.renzozavala.billeterasegura.comprobante;

import com.renzozavala.billeterasegura.comprobante.ComprobanteService.Verificacion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Comprobantes")
@SecurityRequirement(name = "token")
public class ComprobanteController {

    public record CodigoResponse(String codigo) {
    }

    public record VerificarRequest(
            @NotBlank(message = "Falta el código del comprobante")
            @Size(max = 300, message = "Ese código no es de un comprobante")
            String codigo) {
    }

    private final ComprobanteService servicio;

    public ComprobanteController(ComprobanteService servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/api/transferencias/{id}/comprobante")
    @Operation(summary = "Pedir el código firmado de un envío completado")
    public CodigoResponse codigo(@PathVariable UUID id, @AuthenticationPrincipal Jwt token) {
        return new CodigoResponse(servicio.crear(id, UUID.fromString(token.getSubject())));
    }

    @PostMapping("/api/comprobantes/verificar")
    @Operation(summary = "Comprobar si un comprobante es real y si es para mí")
    public Verificacion verificar(@Valid @RequestBody VerificarRequest datos, @AuthenticationPrincipal Jwt token) {
        return servicio.verificar(datos.codigo(), UUID.fromString(token.getSubject()));
    }
}
