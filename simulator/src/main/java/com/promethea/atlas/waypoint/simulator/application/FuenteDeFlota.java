package com.promethea.atlas.waypoint.simulator.application;

import java.util.List;

/**
 * Puerto de salida: de dónde salen los vehículos y sus rutas (etapa 2 de P08).
 *
 * <p>Sin adaptador: depende de G-WPT-033, que decide entre Postgres con un usuario de solo lectura,
 * la API REST del backend o un archivo. Hasta entonces la aplicación no arranca contra Kafka; las
 * pruebas usan una fuente escrita a mano.
 */
public interface FuenteDeFlota {

    /**
     * Hasta {@code cuantos} vehículos operativos, cada uno con una ruta activa y sus puntos en
     * orden. Si hay menos rutas que vehículos, las rutas se repiten. Vacía si no hay vehículos o no
     * hay rutas.
     */
    List<VehiculoEnRuta> cargar(int cuantos);
}
