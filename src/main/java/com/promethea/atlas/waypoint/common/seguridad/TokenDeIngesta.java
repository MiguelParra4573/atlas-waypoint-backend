package com.promethea.atlas.waypoint.common.seguridad;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * El token de un dispositivo para la ingesta HTTP: 32 bytes aleatorios en base64url. Solo se guarda
 * su hash SHA-256; el token en claro se muestra una vez al generarlo. Con 256 bits de entropía no
 * hace falta un hash lento: no hay diccionario que atacar.
 */
public final class TokenDeIngesta {

    private static final int BYTES = 32;
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private TokenDeIngesta() {}

    public static String generar() {
        byte[] bytes = new byte[BYTES];
        ALEATORIO.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** SHA-256 en hexadecimal (64 caracteres). */
    public static String hash(String token) {
        try {
            byte[] resumen =
                    MessageDigest.getInstance("SHA-256")
                            .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumen);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("La JVM no trae SHA-256", e);
        }
    }

    /** Compara en tiempo constante el hash del token recibido con el guardado. */
    public static boolean coincide(String token, String hashGuardado) {
        return MessageDigest.isEqual(
                hash(token).getBytes(StandardCharsets.US_ASCII),
                hashGuardado.getBytes(StandardCharsets.US_ASCII));
    }
}
