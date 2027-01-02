package com.promethea.atlas.waypoint.delivery.infrastructure.osrm;

import java.util.List;

/** Polilínea codificada con 5 decimales, el formato que entienden las librerías de mapas. */
final class Polilinea {

    private Polilinea() {}

    /**
     * Codifica los puntos, que llegan como GeoJSON (longitud, latitud). Omite los repetidos
     * seguidos; siempre deja al menos dos, para que un tramo de largo cero siga siendo una línea.
     */
    static String codificar(List<List<Double>> puntos) {
        StringBuilder salida = new StringBuilder();
        long latAnterior = 0;
        long lonAnterior = 0;
        int escritos = 0;
        for (List<Double> punto : puntos) {
            long lon = Math.round(punto.get(0) * 1e5);
            long lat = Math.round(punto.get(1) * 1e5);
            if (escritos > 0 && lat == latAnterior && lon == lonAnterior) {
                continue;
            }
            agregar(salida, lat - latAnterior);
            agregar(salida, lon - lonAnterior);
            latAnterior = lat;
            lonAnterior = lon;
            escritos++;
        }
        if (escritos == 1) {
            agregar(salida, 0);
            agregar(salida, 0);
        }
        return salida.toString();
    }

    private static void agregar(StringBuilder salida, long diferencia) {
        long valor = diferencia < 0 ? ~(diferencia << 1) : diferencia << 1;
        while (valor >= 0x20) {
            salida.append((char) ((0x20 | (valor & 0x1f)) + 63));
            valor >>= 5;
        }
        salida.append((char) (valor + 63));
    }
}
