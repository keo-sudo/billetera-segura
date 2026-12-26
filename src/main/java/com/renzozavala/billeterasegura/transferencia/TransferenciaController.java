package com.renzozavala.billeterasegura.transferencia;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Transferencias")
public class TransferenciaController {

    private final TransferenciaService servicio;

    public TransferenciaController(TransferenciaService servicio) {
        this.servicio = servicio;
    }

    @PostMapping("/api/transferencias")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Enviar dinero ficticio a otra cuenta")
    public TransferenciaResponse transferir(
            @RequestHeader("Idempotency-Key") UUID claveEnvio,
            @Valid @RequestBody CrearTransferenciaRequest datos) {
        return TransferenciaResponse.de(servicio.transferir(claveEnvio, datos));
    }

    @GetMapping("/api/cuentas/{cuentaId}/movimientos")
    @Operation(summary = "Ver el historial de una cuenta, del mas reciente al mas antiguo")
    public List<MovimientoResponse> movimientos(
            @PathVariable UUID cuentaId,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int tamano) {
        return servicio.movimientos(cuentaId, pagina, tamano);
    }
}