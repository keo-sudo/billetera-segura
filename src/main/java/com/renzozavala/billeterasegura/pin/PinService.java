package com.renzozavala.billeterasegura.pin;

import com.renzozavala.billeterasegura.cuenta.CuentaService;
import com.renzozavala.billeterasegura.proteccion.LimiteDeIntentos;
import com.renzozavala.billeterasegura.usuario.AuthService;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PinService {

    private static final Set<String> MUY_FACILES = Set.of("123456", "654321", "123123", "112233");

    private final PinRepository pines;
    private final CuentaService cuentas;
    private final AuthService usuarios;
    private final PasswordEncoder codificador;
    private final LimiteDeIntentos limites;

    public PinService(
            PinRepository pines,
            CuentaService cuentas,
            AuthService usuarios,
            PasswordEncoder codificador,
            LimiteDeIntentos limites) {
        this.pines = pines;
        this.cuentas = cuentas;
        this.usuarios = usuarios;
        this.codificador = codificador;
        this.limites = limites;
    }

    @Transactional(readOnly = true)
    public boolean tienePin(UUID usuarioId) {
        return pines.existsById(usuarioId);
    }

    @Transactional
    public void configurar(UUID usuarioId, String contrasena, String pin, String emergencia, BigDecimal senuelo) {
        if (pin.equals(emergencia)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Los dos PIN deben ser distintos");
        }
        if (esFacil(pin) || esFacil(emergencia)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Elige un PIN más difícil de adivinar");
        }
        String clave = contarIntento("pin-cambio", usuarioId);
        PinDeSeguridad actual = pines.buscarYBloquear(usuarioId).orElseGet(() -> new PinDeSeguridad(usuarioId));
        boolean coincide = usuarios.contrasenaCorrecta(usuarioId, contrasena);
        // En una emergencia no se puede cambiar, y se responde como si la contrasena estuviera mal.
        if (!coincide || actual.enEmergencia()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Contraseña incorrecta");
        }
        cuentas.buscarDeUsuario(usuarioId);
        actual.cambiar(codificador.encode(pin), codificador.encode(emergencia), senuelo);
        pines.save(actual);
        limites.olvidar(clave);
    }

    /** Para la demo, con los PIN ya cifrados. */
    @Transactional
    public void asignar(UUID usuarioId, String pinHash, String emergenciaHash, BigDecimal senuelo) {
        PinDeSeguridad nuevo = new PinDeSeguridad(usuarioId);
        nuevo.cambiar(pinHash, emergenciaHash, senuelo);
        pines.saveAndFlush(nuevo);
    }

    /** Los dos PIN abren la app con la misma respuesta. Solo aqui se sabe cual se uso. */
    @Transactional
    public String entrar(UUID usuarioId, String pin) {
        String clave = contarIntento("pin", usuarioId);
        PinDeSeguridad guardado = pines.buscarYBloquear(usuarioId).orElseThrow(PinService::pinIncorrecto);

        // Siempre se comparan los dos, para que el tiempo de respuesta no delate cual era.
        boolean esNormal = codificador.matches(pin, guardado.getPinHash());
        boolean esEmergencia = codificador.matches(pin, guardado.getEmergenciaHash());
        if (!esNormal && !esEmergencia) {
            throw pinIncorrecto();
        }
        // El PIN normal no termina la emergencia: al ladron le bastaria con pedir "el otro PIN".
        if (esEmergencia && !guardado.enEmergencia()) {
            UUID cuentaId = pines.buscarCuentaId(usuarioId).orElseThrow(PinService::pinIncorrecto);
            guardado.activarEmergencia(cuentas.buscarParaMover(cuentaId).getSaldo());
        }
        limites.olvidar(clave);
        return usuarios.tokenConPin(usuarioId);
    }

    /** Termina la emergencia. Pide la contrasena y el PIN normal, que el ladron no tiene. */
    @Transactional
    public void recuperar(UUID usuarioId, String contrasena, String pin) {
        String clave = contarIntento("pin-recuperar", usuarioId);
        PinDeSeguridad guardado = pines.buscarYBloquear(usuarioId).orElseThrow(PinService::datosIncorrectos);

        boolean contrasenaCorrecta = usuarios.contrasenaCorrecta(usuarioId, contrasena);
        boolean esNormal = codificador.matches(pin, guardado.getPinHash());
        boolean esEmergencia = codificador.matches(pin, guardado.getEmergenciaHash());
        if (!contrasenaCorrecta || (!esNormal && !esEmergencia)) {
            throw datosIncorrectos();
        }
        // Con el PIN de emergencia responde que todo salio bien, pero no libera nada.
        if (esNormal) {
            guardado.terminarEmergencia();
        }
        limites.olvidar(clave);
    }

    private String contarIntento(String accion, UUID usuarioId) {
        String clave = accion + ":" + usuarioId;
        limites.registrar(clave, 5, Duration.ofMinutes(15));
        return clave;
    }

    private static boolean esFacil(String pin) {
        return pin.chars().distinct().count() == 1 || MUY_FACILES.contains(pin);
    }

    private static ResponseStatusException pinIncorrecto() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "PIN incorrecto");
    }

    private static ResponseStatusException datosIncorrectos() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "Contraseña o PIN incorrectos");
    }
}
