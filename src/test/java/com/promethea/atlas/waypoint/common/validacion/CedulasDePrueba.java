package com.promethea.atlas.waypoint.common.validacion;

/** Cédulas válidas para las fixtures: generadas por el algoritmo, no escritas a mano. */
public final class CedulasDePrueba {

    public static final String UNO = valida(100001);
    public static final String DOS = valida(200002);

    private CedulasDePrueba() {}

    /** Cédula válida de Pichincha (17) con el número dado en los seis últimos dígitos base. */
    public static String valida(int numero) {
        String base = "170" + String.format("%06d", numero);
        int[] coeficientes = {2, 1, 2, 1, 2, 1, 2, 1, 2};
        int suma = 0;
        for (int i = 0; i < 9; i++) {
            int producto = (base.charAt(i) - '0') * coeficientes[i];
            suma += producto > 9 ? producto - 9 : producto;
        }
        return base + (10 - suma % 10) % 10;
    }
}
