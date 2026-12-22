package com.promethea.atlas.waypoint.common.validacion;

import org.jspecify.annotations.Nullable;

/**
 * Regla única de la cédula ecuatoriana (ficha T02): diez dígitos, provincia 01 a 24 o 30, tercer
 * dígito menor que 6 y verificador por módulo 10.
 */
public final class Cedulas {

    private static final int[] COEFICIENTES = {2, 1, 2, 1, 2, 1, 2, 1, 2};

    private Cedulas() {}

    /** Quita espacios y guiones, que el usuario suele escribir al copiar. */
    public static String normalizar(String cedula) {
        return cedula.replaceAll("[\\s-]", "");
    }

    /**
     * Como {@link #normalizar(String)}, pero un nulo o un blanco queda como nulo (campo opcional).
     */
    public static @Nullable String normalizarONulo(@Nullable String cedula) {
        if (cedula == null) {
            return null;
        }
        String limpia = normalizar(cedula);
        return limpia.isEmpty() ? null : limpia;
    }

    public static boolean esValida(@Nullable String cedula) {
        if (cedula == null) {
            return false;
        }
        String digitos = normalizar(cedula);
        if (digitos.length() != 10 || !soloDigitos(digitos)) {
            return false;
        }
        int provincia = Integer.parseInt(digitos.substring(0, 2));
        if ((provincia < 1 || provincia > 24) && provincia != 30) {
            return false;
        }
        if (digitos.charAt(2) - '0' >= 6) {
            return false;
        }
        int suma = 0;
        for (int i = 0; i < COEFICIENTES.length; i++) {
            int producto = (digitos.charAt(i) - '0') * COEFICIENTES[i];
            suma += producto > 9 ? producto - 9 : producto;
        }
        int verificador = (10 - suma % 10) % 10;
        return verificador == digitos.charAt(9) - '0';
    }

    private static boolean soloDigitos(String texto) {
        return texto.chars().allMatch(c -> c >= '0' && c <= '9');
    }
}
