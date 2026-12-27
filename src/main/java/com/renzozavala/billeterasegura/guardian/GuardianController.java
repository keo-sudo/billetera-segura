package com.renzozavala.billeterasegura.guardian;

import com.renzozavala.billeterasegura.guardian.GuardianService.MiGuardian;
import com.renzozavala.billeterasegura.guardian.GuardianService.Protegido;
import com.renzozavala.billeterasegura.transferencia.RevisionService;
import com.renzozavala.billeterasegura.transferencia.RevisionService.EnvioPorRevisar;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/guardian")
@Tag(name = "Guardián")
@SecurityRequirement(name = "token")
public class GuardianController {

    public record InvitarRequest(
            @NotNull(message = "El celular es obligatorio")
            @Pattern(regexp = "9[0-9]{8}", message = "El celular debe tener 9 dígitos y empezar con 9")
            String celular,

            @NotBlank(message = "La contraseña es obligatoria")
            @Size(max = 72, message = "La contraseña es demasiado larga")
            String contrasena) {
    }

    public record QuitarRequest(
            @NotBlank(message = "La contraseña es obligatoria")
            @Size(max = 72, message = "La contraseña es demasiado larga")
            String contrasena) {
    }

    public record PanelResponse(
            MiGuardian miGuardian, List<Protegido> aQuienesCuido, List<EnvioPorRevisar> porRevisar) {
    }

    private final GuardianService guardianes;
    private final RevisionService revision;

    public GuardianController(GuardianService guardianes, RevisionService revision) {
        this.guardianes = guardianes;
        this.revision = revision;
    }

    @GetMapping
    @Operation(summary = "Ver mi guardián, a quiénes cuido y qué envíos debo revisar")
    public PanelResponse panel(@AuthenticationPrincipal Jwt token) {
        UUID yo = usuario(token);
        return new PanelResponse(
                guardianes.miGuardian(yo).orElse(null), guardianes.aQuienesCuido(yo), revision.pendientes(yo));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Invitar a alguien a ser mi guardián")
    public void invitar(@Valid @RequestBody InvitarRequest datos, @AuthenticationPrincipal Jwt token) {
        guardianes.invitar(usuario(token), datos.contrasena(), datos.celular());
    }

    @PostMapping("/quitar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Quitar a mi guardián. Tarda 24 horas")
    public void quitar(@Valid @RequestBody QuitarRequest datos, @AuthenticationPrincipal Jwt token) {
        guardianes.quitar(usuario(token), datos.contrasena());
    }

    @PostMapping("/conservar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Arrepentirme de quitar a mi guardián")
    public void conservar(@AuthenticationPrincipal Jwt token) {
        guardianes.conservar(usuario(token));
    }

    @PostMapping("/protegidos/{id}/aceptar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Aceptar ser guardián de alguien")
    public void aceptar(@PathVariable UUID id, @AuthenticationPrincipal Jwt token) {
        guardianes.aceptar(usuario(token), id);
    }

    @DeleteMapping("/protegidos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Rechazar la invitación o dejar de ser guardián")
    public void dejarDeCuidar(@PathVariable UUID id, @AuthenticationPrincipal Jwt token) {
        guardianes.dejarDeCuidar(usuario(token), id);
    }

    @PostMapping("/envios/{id}/aprobar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Aprobar un envío retenido de alguien que cuido")
    public void aprobar(@PathVariable UUID id, @AuthenticationPrincipal Jwt token) {
        revision.aprobar(id, usuario(token));
    }

    @PostMapping("/envios/{id}/rechazar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Rechazar un envío retenido de alguien que cuido")
    public void rechazar(@PathVariable UUID id, @AuthenticationPrincipal Jwt token) {
        revision.rechazar(id, usuario(token));
    }

    private static UUID usuario(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
