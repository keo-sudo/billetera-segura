package com.renzozavala.billeterasegura.comprobante;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Pone y comprueba el sello de un comprobante con HMAC-SHA256.
 * Solo el servidor tiene la clave, asi que nadie mas puede crear un sello valido.
 */
@Component
public class SelloDeComprobante {

    private static final String VERSION = "BS1";
    private static final String ALGORITMO = "HmacSHA256";

    private final SecretKeySpec clave;

    public SelloDeComprobante(@Value("${app.comprobante.secreto}") String secreto) {
        byte[] bytes = secreto.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("COMPROBANTE_SECRET debe tener al menos 32 caracteres");
        }
        this.clave = new SecretKeySpec(bytes, ALGORITMO);
    }

    /** Devuelve "version.datos.sello". Los datos se pueden leer, pero no cambiar. */
    public String sellar(String datos) {
        String cuerpo = VERSION + "." + codificar(datos.getBytes(StandardCharsets.UTF_8));
        return cuerpo + "." + codificar(firmar(cuerpo));
    }

    /** Devuelve los datos solo si el sello es valido. */
    public Optional<String> abrir(String codigo) {
        String[] partes = codigo.strip().split("\\.", -1);
        if (partes.length != 3 || !VERSION.equals(partes[0])) {
            return Optional.empty();
        }
        try {
            byte[] sello = Base64.getUrlDecoder().decode(partes[2]);
            // Compara siempre en el mismo tiempo, para no dar pistas de cuantos bytes coinciden.
            if (!MessageDigest.isEqual(sello, firmar(partes[0] + "." + partes[1]))) {
                return Optional.empty();
            }
            return Optional.of(new String(Base64.getUrlDecoder().decode(partes[1]), StandardCharsets.UTF_8));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private byte[] firmar(String texto) {
        try {
            Mac mac = Mac.getInstance(ALGORITMO);
            mac.init(clave);
            return mac.doFinal(texto.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo firmar el comprobante", e);
        }
    }

    private static String codificar(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
