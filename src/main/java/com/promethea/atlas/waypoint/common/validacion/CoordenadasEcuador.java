package com.promethea.atlas.waypoint.common.validacion;

/** Caja de Ecuador continental y Galápagos que acepta el sistema (ficha T02). */
public final class CoordenadasEcuador {

    public static final double LATITUD_MINIMA = -5.02;
    public static final double LATITUD_MAXIMA = 1.46;
    public static final double LONGITUD_MINIMA = -81.1;
    public static final double LONGITUD_MAXIMA = -75.18;

    private CoordenadasEcuador() {}

    public static boolean latitudValida(double latitud) {
        return latitud >= LATITUD_MINIMA && latitud <= LATITUD_MAXIMA;
    }

    public static boolean longitudValida(double longitud) {
        return longitud >= LONGITUD_MINIMA && longitud <= LONGITUD_MAXIMA;
    }

    public static boolean contiene(double latitud, double longitud) {
        return latitudValida(latitud) && longitudValida(longitud);
    }
}
