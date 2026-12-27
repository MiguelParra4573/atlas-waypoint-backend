package com.promethea.atlas.waypoint.common.validacion;

import org.jspecify.annotations.Nullable;

/** Regla única del IMEI (ficha T02): quince dígitos y suma de Luhn múltiplo de diez. */
public final class Imeis {

    private Imeis() {}

    /** Quita espacios y guiones. */
    public static String normalizar(String imei) {
        return imei.replaceAll("[\\s-]", "");
    }

    /** Para el log: solo se ven los cuatro últimos caracteres. */
    public static String enmascarar(String imei) {
        int visibles = Math.min(4, imei.length());
        return "***********" + imei.substring(imei.length() - visibles).replaceAll("[^0-9]", "?");
    }

    public static boolean esValido(@Nullable String imei) {
        if (imei == null) {
            return false;
        }
        String digitos = normalizar(imei);
        if (digitos.length() != 15 || !digitos.chars().allMatch(c -> c >= '0' && c <= '9')) {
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
