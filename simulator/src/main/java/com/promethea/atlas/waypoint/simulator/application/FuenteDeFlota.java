package com.promethea.atlas.waypoint.simulator.application;

import java.util.List;

/**
 * Puerto de salida: de dónde salen los vehículos y sus rutas (etapa 2 de P08).
 *
 * <p>Lo implementa FuenteDeFlotaPostgres, que lee la base del backend con un usuario de solo
 * lectura (G-WPT-033, opción a). Las pruebas de la simulación usan una fuente escrita a mano.
 */
public interface FuenteDeFlota {

    /**
     * Hasta {@code cuantos} vehículos operativos, cada uno con una ruta activa y sus puntos en
     * orden. Si hay menos rutas que vehículos, las rutas se repiten. Vacía si no hay vehículos o no
     * hay rutas.
     */
    List<VehiculoEnRuta> cargar(int cuantos);
}
