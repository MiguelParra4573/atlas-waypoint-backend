package com.promethea.atlas.waypoint.security.domain;

import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Desde dónde se abrió una sesión. Los dos datos los escribe el cliente, así que se limpian: sin
 * caracteres de control y recortados a lo que cabe en la base.
 */
public record OrigenDeSesion(@Nullable String ip, @Nullable String userAgent) {

    private static final int LARGO_IP = 64;
    private static final int LARGO_AGENTE = 255;
    private static final Pattern INVISIBLES = Pattern.compile("[\\p{Cc}\\p{Cf}]");

    public OrigenDeSesion {
        ip = limpio(ip, LARGO_IP);
        userAgent = limpio(userAgent, LARGO_AGENTE);
    }

    private static @Nullable String limpio(@Nullable String texto, int largo) {
        if (texto == null) {
            return null;
        }
        String visible = INVISIBLES.matcher(texto).replaceAll("").strip();
        if (visible.length() > largo) {
            // Sin partir un par sustituto por la mitad.
            int corte = Character.isHighSurrogate(visible.charAt(largo - 1)) ? largo - 1 : largo;
            visible = visible.substring(0, corte);
        }
        return visible.isEmpty() ? null : visible;
    }

    /** Sin la IP, para que no termine en un log. */
    @Override
    public String toString() {
        return "OrigenDeSesion[userAgent=%s]".formatted(userAgent);
    }
}
