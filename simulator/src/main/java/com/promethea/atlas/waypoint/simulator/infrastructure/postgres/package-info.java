/**
 * La entrada del simulador: lee de Postgres los vehículos operativos y las rutas con sus puntos
 * (G-WPT-033, opción a). Solo lectura, con un usuario que solo tiene SELECT y la conexión marcada
 * read-only. Acopla el simulador a tres tablas del esquema del backend: es un límite declarado.
 *
 * <p>Fase 3: P08.
 */
package com.promethea.atlas.waypoint.simulator.infrastructure.postgres;
