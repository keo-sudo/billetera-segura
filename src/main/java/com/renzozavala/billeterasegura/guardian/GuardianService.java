package com.renzozavala.billeterasegura.guardian;

import com.renzozavala.billeterasegura.demo.GruposDemo;
import com.renzozavala.billeterasegura.pin.ModoEmergencia;
import com.renzozavala.billeterasegura.pin.PinDeSeguridad;
import com.renzozavala.billeterasegura.proteccion.LimiteDeIntentos;
import com.renzozavala.billeterasegura.usuario.AuthService;
import com.renzozavala.billeterasegura.usuario.Usuario;
import com.renzozavala.billeterasegura.usuario.UsuarioRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class GuardianService {

    public record MiGuardian(String nombre, String celular, boolean aceptado, Instant terminaEn) {
    }

    /** Lo que ve el guardian de quien cuida: nunca su saldo ni su historial. */
    public record Protegido(UUID id, String nombre, boolean aceptado, Instant terminaEn, Instant emergenciaDesde) {
    }

    private final GuardianRepository guardianes;
    private final UsuarioRepository usuarios;
    private final AuthService cuentas;
    private final ModoEmergencia emergencia;
    private final LimiteDeIntentos limites;
    private final GruposDemo grupos;
    private final Duration tiempoParaQuitar;

    public GuardianService(
            GuardianRepository guardianes,
            UsuarioRepository usuarios,
            AuthService cuentas,
            ModoEmergencia emergencia,
            LimiteDeIntentos limites,
            GruposDemo grupos,
            @Value("${app.guardian.tiempo-para-quitar}") Duration tiempoParaQuitar) {
        this.guardianes = guardianes;
        this.usuarios = usuarios;
        this.cuentas = cuentas;
        this.emergencia = emergencia;
        this.limites = limites;
        this.grupos = grupos;
        this.tiempoParaQuitar = tiempoParaQuitar;
    }

    @Transactional(readOnly = true)
    public Optional<MiGuardian> miGuardian(UUID usuarioId) {
        return guardianes.findById(usuarioId).filter(g -> !g.terminado()).map(g -> {
            Usuario guardian = cuentas.buscar(g.getGuardianId());
            return new MiGuardian(guardian.getNombre(), guardian.getCelular(), g.isAceptado(), g.getTerminaEn());
        });
    }

    @Transactional(readOnly = true)
    public List<Protegido> aQuienesCuido(UUID guardianId) {
        boolean yoEnEmergencia = emergencia.activo(guardianId).isPresent();
        return guardianes.findByGuardianIdOrderByCreadoEn(guardianId).stream()
                .filter(g -> !g.terminado())
                .map(g -> new Protegido(
                        g.getProtegidoId(),
                        cuentas.buscar(g.getProtegidoId()).getNombre(),
                        g.isAceptado(),
                        g.getTerminaEn(),
                        g.cuida() && !yoEnEmergencia ? emergenciaDe(g.getProtegidoId()) : null))
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean tieneGuardian(UUID usuarioId) {
        // Las cuentas de prueba y demostracion no tienen dueno.
        return usuarioId != null && guardianes.findById(usuarioId).filter(Guardian::cuida).isPresent();
    }

    /** Si el propio guardian esta en una emergencia, no puede decidir por nadie. */
    @Transactional(readOnly = true)
    public boolean puedeRevisar(UUID guardianId, UUID protegidoId) {
        return protegidoId != null
                && guardianes.findById(protegidoId)
                        .filter(Guardian::cuida)
                        .filter(g -> g.getGuardianId().equals(guardianId))
                        .isPresent()
                && emergencia.activo(guardianId).isEmpty();
    }

    @Transactional
    public void invitar(UUID usuarioId, String contrasena, String celular) {
        comprobarContrasena(usuarioId, contrasena);
        UUID guardianId = usuarios.findByCelular(celular)
                .map(Usuario::getId)
                .filter(id -> grupos.sePuedenVer(usuarioId, id))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No hay ninguna cuenta con ese celular"));
        if (guardianId.equals(usuarioId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No puedes ser tu propio guardián");
        }

        Guardian guardian = guardianes.buscarYBloquear(usuarioId).orElseGet(() -> new Guardian(usuarioId));
        // Cambiarlo directo se saltaria la espera de quitarlo.
        if (guardian.cuida()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya tienes un guardián");
        }
        guardian.invitar(guardianId);
        try {
            guardianes.saveAndFlush(guardian);
        } catch (DataIntegrityViolationException e) {
            // Dos invitaciones a la vez: la base solo acepta una.
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya enviaste una invitación");
        }
    }

    /** Para la demo: queda aceptado de una vez. */
    @Transactional
    public void asignar(UUID protegidoId, UUID guardianId) {
        Guardian guardian = new Guardian(protegidoId);
        guardian.invitar(guardianId);
        guardian.aceptar();
        guardianes.saveAndFlush(guardian);
    }

    @Transactional
    public void aceptar(UUID guardianId, UUID protegidoId) {
        buscarComoGuardian(guardianId, protegidoId).aceptar();
    }

    /** Sirve para rechazar la invitacion y tambien para dejar de ser guardian. */
    @Transactional
    public void dejarDeCuidar(UUID guardianId, UUID protegidoId) {
        guardianes.delete(buscarComoGuardian(guardianId, protegidoId));
    }

    /** Un estafador haria quitar al guardian antes del envio: por eso no es inmediato. */
    @Transactional
    public void quitar(UUID usuarioId, String contrasena) {
        comprobarContrasena(usuarioId, contrasena);
        Guardian guardian = buscarElMio(usuarioId);
        if (guardian.isAceptado()) {
            guardian.terminar(Instant.now().plus(tiempoParaQuitar));
        } else {
            guardianes.delete(guardian);
        }
    }

    @Transactional
    public void conservar(UUID usuarioId) {
        buscarElMio(usuarioId).conservar();
    }

    private Instant emergenciaDe(UUID usuarioId) {
        return emergencia.activo(usuarioId).map(PinDeSeguridad::getEmergenciaDesde).orElse(null);
    }

    private Guardian buscarElMio(UUID usuarioId) {
        return guardianes.buscarYBloquear(usuarioId)
                .filter(g -> !g.terminado())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No tienes un guardián"));
    }

    private Guardian buscarComoGuardian(UUID guardianId, UUID protegidoId) {
        return guardianes.buscarYBloquear(protegidoId)
                .filter(g -> !g.terminado() && g.getGuardianId().equals(guardianId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe esa invitación"));
    }

    // Con el PIN de emergencia responde como si la contrasena estuviera mal, sin delatar nada.
    private void comprobarContrasena(UUID usuarioId, String contrasena) {
        String clave = "guardian-contrasena:" + usuarioId;
        limites.registrar(clave, 5, Duration.ofMinutes(15));
        boolean coincide = cuentas.contrasenaCorrecta(usuarioId, contrasena);
        if (!coincide || emergencia.activo(usuarioId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Contraseña incorrecta");
        }
        limites.olvidar(clave);
    }
}
