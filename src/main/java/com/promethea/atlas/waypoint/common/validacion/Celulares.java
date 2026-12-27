package com.promethea.atlas.waypoint.common.validacion;

import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** Regla única del celular ecuatoriano. La forma que se guarda es siempre {@code 09XXXXXXXX}. */
public final class Celulares {

    private static final Pattern SEPARADORES = Pattern.compile("[\\s\\p{Z}-]");
    private static final Pattern NACIONAL = Pattern.compile("09[0-9]{8}");
    private static final String PREFIJO_DE_PAIS = "+593";

    private Celulares() {}

    /** Quita espacios y guiones y cambia el prefijo {@code +593} por el cero inicial. */
    public static String normalizar(String celular) {
        String limpio = SEPARADORES.matcher(celular).replaceAll("");
        return limpio.startsWith(PREFIJO_DE_PAIS)
                ? "0" + limpio.substring(PREFIJO_DE_PAIS.length())
                : limpio;
    }

    /**
     * Como {@link #normalizar(String)}, pero un nulo o un blanco queda como nulo (campo opcional).
     */
    public static @Nullable String normalizarONulo(@Nullable String celular) {
        if (celular == null) {
            return null;
        }
        String limpio = normalizar(celular);
        return limpio.isEmpty() ? null : limpio;
    }

    public static boolean esValido(@Nullable String celular) {
        return celular != null && NACIONAL.matcher(normalizar(celular)).matches();
    }
}
