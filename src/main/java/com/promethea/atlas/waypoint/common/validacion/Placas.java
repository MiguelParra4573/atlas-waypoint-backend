package com.promethea.atlas.waypoint.common.validacion;

import java.util.Locale;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Regla única de la placa ecuatoriana: tres letras, guion y tres o cuatro dígitos, con la primera
 * letra como código de provincia vigente (ficha T02). Sin Spring: lo usan el validador, los DTO y
 * los servicios.
 */
public final class Placas {

    /** Letras de provincia: A Azuay, B Bolívar, U Cañar, C Carchi, X Cotopaxi, etc. */
    private static final String PROVINCIAS = "ABUCXHOEWGILRMVNSPKQTZYJ";

    private static final Pattern FORMATO = Pattern.compile("^[A-Z]{3}-\\d{3,4}$");

    private Placas() {}

    /** Recorta y pasa a mayúsculas. */
    public static String normalizar(String placa) {
        return placa.strip().toUpperCase(Locale.ROOT);
    }

    /**
     * Como {@link #normalizar(String)}, pero deja el nulo como nulo: para DTO con campo opcional.
     */
    public static @Nullable String normalizarONulo(@Nullable String placa) {
        return placa == null ? null : normalizar(placa);
    }

    /** Verdadero si la placa, ya normalizada, cumple el formato y la letra de provincia. */
    public static boolean esValida(@Nullable String placa) {
        if (placa == null) {
            return false;
        }
        String normalizada = normalizar(placa);
        return FORMATO.matcher(normalizada).matches()
                && PROVINCIAS.indexOf(normalizada.charAt(0)) >= 0;
    }
}
