package com.renzozavala.billeterasegura.demo;

import com.renzozavala.billeterasegura.comprobante.ComprobanteService;
import com.renzozavala.billeterasegura.cuenta.Cuenta;
import com.renzozavala.billeterasegura.cuenta.CuentaService;
import com.renzozavala.billeterasegura.guardian.GuardianService;
import com.renzozavala.billeterasegura.pin.PinService;
import com.renzozavala.billeterasegura.transferencia.CrearTransferenciaRequest;
import com.renzozavala.billeterasegura.transferencia.EsperaService;
import com.renzozavala.billeterasegura.transferencia.TransferenciaService;
import com.renzozavala.billeterasegura.usuario.AuthService;
import com.renzozavala.billeterasegura.usuario.Usuario;
import com.renzozavala.billeterasegura.usuario.UsuarioRepository;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Arma para cada visitante un grupo de cuentas ficticias con las que probar los cuatro retos. */
@Service
public class DemoService {

    // No son secretos: la app se los muestra al visitante para que pueda hacer los retos.
    private static final String CONTRASENA = "demo-billetera";
    private static final String PIN = "274906";
    private static final String PIN_DE_EMERGENCIA = "859143";
    private static final BigDecimal SENUELO = new BigDecimal("80.00");
    private static final BigDecimal PAGO = new BigDecimal("50.00");

    /** Lo que muestra la imagen y el codigo que lleva su QR. */
    public record Captura(BigDecimal montoEnLaImagen, String de, Instant fecha, String codigo) {
    }

    public record DatosDeLaDemo(
            String contrasena, String pin, String pinEmergencia, List<Captura> capturas, Instant venceEn) {
    }

    private record Demo(UUID id, UUID pagoId, Instant creadaEn) {
    }

    private final UsuarioRepository usuarios;
    private final AuthService sesiones;
    private final CuentaService cuentas;
    private final TransferenciaService transferencias;
    private final EsperaService espera;
    private final GuardianService guardianes;
    private final PinService pines;
    private final ComprobanteService comprobantes;
    private final JdbcClient jdbc;
    private final Duration tiempo;
    private final int maximo;
    // Cifrar es lento a proposito. Como son datos publicos, se cifran una sola vez al encender.
    private final String contrasenaHash;
    private final String pinHash;
    private final String emergenciaHash;

    public DemoService(
            UsuarioRepository usuarios,
            AuthService sesiones,
            CuentaService cuentas,
            TransferenciaService transferencias,
            EsperaService espera,
            GuardianService guardianes,
            PinService pines,
            ComprobanteService comprobantes,
            JdbcClient jdbc,
            PasswordEncoder codificador,
            @Value("${app.demo.tiempo}") Duration tiempo,
            @Value("${app.demo.maximo}") int maximo) {
        this.usuarios = usuarios;
        this.sesiones = sesiones;
        this.cuentas = cuentas;
        this.transferencias = transferencias;
        this.espera = espera;
        this.guardianes = guardianes;
        this.pines = pines;
        this.comprobantes = comprobantes;
        this.jdbc = jdbc;
        this.tiempo = tiempo;
        this.maximo = maximo;
        this.contrasenaHash = codificador.encode(CONTRASENA);
        this.pinHash = codificador.encode(PIN);
        this.emergenciaHash = codificador.encode(PIN_DE_EMERGENCIA);
    }

    /** Crea el grupo completo y devuelve el token del visitante. Si algo falla, no queda nada a medias. */
    @Transactional
    public String crear() {
        int activas = jdbc.sql("SELECT count(*) FROM demos").query(Integer.class).single();
        if (activas >= maximo) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Hay demasiadas personas probando la demo. Vuelve en un rato");
        }

        UUID demoId = UUID.randomUUID();
        Cuenta visitante = crearPersona(demoId, "Visitante");
        Cuenta rosa = crearPersona(demoId, "Rosa Flores");
        Cuenta luis = crearPersona(demoId, "Luis Rojas");
        Cuenta desconocido = crearPersona(demoId, "Premios Express");

        // Un historial corto, para que la app no se vea vacia.
        envejecer(enviarYEntregar(visitante, rosa, "25.00", "Pasajes"), Duration.ofHours(26));
        envejecer(enviarYEntregar(rosa, visitante, "120.00", "Mercado"), Duration.ofHours(5));
        UUID pago = enviarYEntregar(luis, visitante, PAGO.toPlainString(), "Almuerzo");
        envejecer(pago, Duration.ofMinutes(12));

        // Reto del guardian: el visitante protege a Rosa, y a ella la estan estafando.
        guardianes.asignar(rosa.getUsuarioId(), visitante.getUsuarioId());
        enviar(rosa, desconocido, "600.00", "Para cobrar mi premio");

        pines.asignar(visitante.getUsuarioId(), pinHash, emergenciaHash, SENUELO);
        jdbc.sql("INSERT INTO demos (id, visitante_id, pago_id, creada_en) VALUES (?, ?, ?, now())")
                .params(demoId, visitante.getUsuarioId(), pago)
                .update();
        return sesiones.tokenConPin(visitante.getUsuarioId());
    }

    @Transactional(readOnly = true)
    public DatosDeLaDemo datosDe(UUID usuarioId) {
        Demo demo = jdbc.sql("SELECT id, pago_id, creada_en FROM demos WHERE visitante_id = ?")
                .param(usuarioId)
                .query((fila, n) -> new Demo(
                        fila.getObject("id", UUID.class),
                        fila.getObject("pago_id", UUID.class),
                        fila.getTimestamp("creada_en").toInstant()))
                .optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Esta cuenta no es de la demo"));
        Instant fecha = jdbc.sql("SELECT creada_en FROM transferencias WHERE id = ?")
                .param(demo.pagoId())
                .query(Timestamp.class)
                .single()
                .toInstant();
        String codigo = comprobantes.crear(demo.pagoId(), usuarioId);
        BigDecimal inventado = PAGO.multiply(BigDecimal.TEN);
        return new DatosDeLaDemo(
                CONTRASENA,
                PIN,
                PIN_DE_EMERGENCIA,
                List.of(
                        new Captura(inventado, "Luis Rojas", fecha, falsificar(codigo, inventado)),
                        new Captura(PAGO, "Luis Rojas", fecha, codigo)),
                demo.creadaEn().plus(tiempo));
    }

    @Transactional(readOnly = true)
    public List<UUID> buscarVencidas() {
        return jdbc.sql("SELECT id FROM demos WHERE creada_en < ? ORDER BY creada_en LIMIT 100")
                .param(Timestamp.from(Instant.now().minus(tiempo)))
                .query(UUID.class)
                .list();
    }

    /** Borra el grupo entero. Funciona porque ninguna demo se mezcla con cuentas de afuera. */
    @Transactional
    public void borrar(UUID demoId) {
        String personas = "(SELECT usuario_id FROM demo_usuarios WHERE demo_id = :demo)";
        String susCuentas = "(SELECT id FROM cuentas WHERE usuario_id IN " + personas + ")";
        String envios = "(SELECT id FROM transferencias WHERE cuenta_origen_id IN " + susCuentas + ")";
        List<UUID> usuariosDeLaDemo = jdbc.sql("SELECT usuario_id FROM demo_usuarios WHERE demo_id = :demo")
                .param("demo", demoId)
                .query(UUID.class)
                .list();
        for (String orden : List.of(
                "DELETE FROM demos WHERE id = :demo",
                "DELETE FROM verificaciones WHERE transferencia_id IN " + envios,
                "DELETE FROM motivos_riesgo WHERE evaluacion_id IN "
                        + "(SELECT id FROM evaluaciones_riesgo WHERE transferencia_id IN " + envios + ")",
                "DELETE FROM evaluaciones_riesgo WHERE transferencia_id IN " + envios,
                "DELETE FROM asientos WHERE cuenta_id IN " + susCuentas,
                "DELETE FROM transferencias WHERE cuenta_origen_id IN " + susCuentas,
                "DELETE FROM pines WHERE usuario_id IN " + personas,
                "DELETE FROM guardianes WHERE protegido_id IN " + personas,
                "DELETE FROM cuentas WHERE usuario_id IN " + personas,
                "DELETE FROM demo_usuarios WHERE demo_id = :demo")) {
            jdbc.sql(orden).param("demo", demoId).update();
        }
        if (!usuariosDeLaDemo.isEmpty()) {
            jdbc.sql("DELETE FROM usuarios WHERE id IN (:usuarios)").param("usuarios", usuariosDeLaDemo).update();
        }
    }

    private Cuenta crearPersona(UUID demoId, String nombre) {
        Usuario usuario = usuarios.saveAndFlush(
                new Usuario(nombre, UUID.randomUUID() + "@demo.invalid", celularLibre(), contrasenaHash));
        jdbc.sql("INSERT INTO demo_usuarios (usuario_id, demo_id) VALUES (?, ?)")
                .params(usuario.getId(), demoId)
                .update();
        return cuentas.crear(nombre, usuario.getId());
    }

    private String celularLibre() {
        for (int intento = 0; intento < 20; intento++) {
            String celular = "900" + "%06d".formatted(ThreadLocalRandom.current().nextInt(1_000_000));
            if (!usuarios.existsByCelular(celular)) {
                return celular;
            }
        }
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "No se pudo crear la demo. Intenta otra vez");
    }

    private UUID enviar(Cuenta origen, Cuenta destino, String monto, String concepto) {
        return transferencias.transferir(
                        UUID.randomUUID(),
                        new CrearTransferenciaRequest(origen.getId(), destino.getId(), new BigDecimal(monto), concepto))
                .getId();
    }

    private UUID enviarYEntregar(Cuenta origen, Cuenta destino, String monto, String concepto) {
        UUID envio = enviar(origen, destino, monto, concepto);
        espera.entregarYa(envio, origen.getUsuarioId());
        return envio;
    }

    // Los envios de ejemplo parecen de ayer o de hace un rato, no todos del mismo segundo.
    private void envejecer(UUID envio, Duration hace) {
        usuarios.flush();
        Timestamp cuando = Timestamp.from(Instant.now().minus(hace));
        jdbc.sql("UPDATE transferencias SET creada_en = ? WHERE id = ?").params(cuando, envio).update();
        jdbc.sql("UPDATE asientos SET creado_en = ? WHERE transferencia_id = ?").params(cuando, envio).update();
    }

    /** Hace lo mismo que un estafador: cambia el monto dentro del QR y deja el sello anterior. */
    private static String falsificar(String codigo, BigDecimal monto) {
        String[] partes = codigo.split("\\.");
        String[] datos = new String(Base64.getUrlDecoder().decode(partes[1]), StandardCharsets.UTF_8).split("\\|");
        datos[1] = monto.toPlainString();
        String cambiado = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(String.join("|", datos).getBytes(StandardCharsets.UTF_8));
        return partes[0] + "." + cambiado + "." + partes[2];
    }
}
