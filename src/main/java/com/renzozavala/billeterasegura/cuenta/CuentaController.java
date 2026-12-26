package com.renzozavala.billeterasegura.cuenta;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cuentas")
@Tag(name = "Cuentas")
public class CuentaController {

    private final CuentaService servicio;

    public CuentaController(CuentaService servicio) {
        this.servicio = servicio;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear una cuenta con S/ 1000 ficticios")
    public ResponseEntity<CuentaResponse> crear(@Valid @RequestBody CrearCuentaRequest datos) {
        CuentaResponse cuenta = CuentaResponse.de(servicio.crear(datos.titular()));
        return ResponseEntity.created(URI.create("/api/cuentas/" + cuenta.id())).body(cuenta);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Ver una cuenta y su saldo")
    public CuentaResponse ver(@PathVariable UUID id) {
        return CuentaResponse.de(servicio.buscar(id));
    }
}