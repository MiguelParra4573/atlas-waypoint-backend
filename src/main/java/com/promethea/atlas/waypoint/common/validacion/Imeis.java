package com.promethea.atlas.waypoint.common.validacion;

import org.jspecify.annotations.Nullable;

/** Regla única del IMEI (ficha T02): quince dígitos y suma de Luhn múltiplo de diez. */
public final class Imeis {

    private Imeis() {}

    /** Quita espacios y guiones; el nulo sigue nulo. */
    public static @Nullable String normalizar(@Nullable String imei) {
        return imei == null ? null : imei.replaceAll("[\\s-]", "");
    }

    public static boolean esValido(@Nullable String imei) {
        String digitos = normalizar(imei);
        if (digitos == null
                || digitos.length() != 15
                || !digitos.chars().allMatch(c -> c >= '0' && c <= '9')) {
            return false;
        }
        int suma = 0;
        for (int i = 0; i < 15; i++) {
            int digito = digitos.charAt(14 - i) - '0';
            if (i % 2 == 1) {
                digito *= 2;
                if (digito > 9) {
                    digito -= 9;
                }
            }
            suma += digito;
        }
        return suma % 10 == 0;
    }
}
