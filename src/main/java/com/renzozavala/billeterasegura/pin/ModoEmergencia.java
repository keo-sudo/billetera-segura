package com.renzozavala.billeterasegura.pin;

import com.renzozavala.billeterasegura.cuenta.Cuenta;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Responde que se puede ver y gastar. Sin emergencia, es el saldo real. */
@Component
public class ModoEmergencia {

    private final PinRepository pines;

    public ModoEmergencia(PinRepository pines) {
        this.pines = pines;
    }

    @Transactional(readOnly = true)
    public Optional<PinDeSeguridad> activo(UUID usuarioId) {
        // Las cuentas de prueba y demostracion no tienen dueno.
        return usuarioId == null
                ? Optional.empty()
                : pines.findById(usuarioId).filter(PinDeSeguridad::enEmergencia);
    }

    @Transactional(readOnly = true)
    public BigDecimal saldoVisible(Cuenta cuenta) {
        return activo(cuenta.getUsuarioId())
                .map(pin -> pin.getSenueloInicial()
                        .add(pines.sumarVisibles(cuenta.getId(), pin.getEmergenciaDesde(), pin.getMontoSenuelo())
                                .orElse(BigDecimal.ZERO)))
                .orElseGet(cuenta::getSaldo);
    }
}
