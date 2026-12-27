package com.renzozavala.billeterasegura.transferencia;

import com.renzozavala.billeterasegura.cuenta.CuentaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Contactos")
@SecurityRequirement(name = "token")
public class ContactoController {

    private static final int MAXIMO = 30;

    private final ContactoRepository contactos;
    private final CuentaService cuentas;

    public ContactoController(ContactoRepository contactos, CuentaService cuentas) {
        this.contactos = contactos;
        this.cuentas = cuentas;
    }

    @GetMapping("/api/contactos")
    @Operation(summary = "Ver a quiénes les envié, del más reciente al más antiguo")
    public List<ContactoResponse> recientes(@AuthenticationPrincipal Jwt token) {
        // La cuenta sale del token, asi nadie puede pedir los contactos de otro.
        UUID cuentaId = cuentas.buscarDeUsuario(UUID.fromString(token.getSubject())).getId();
        return contactos.recientes(cuentaId, PageRequest.of(0, MAXIMO));
    }
}