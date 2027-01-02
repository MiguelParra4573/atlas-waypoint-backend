/**
 * Adaptador de salida de delivery hacia OSRM, el motor de rutas (G-WPT-056).
 *
 * <p><b>Va aqui:</b> las llamadas HTTP a {@code /table} y {@code /route}, sus tiempos de espera y
 * la traducción de sus respuestas y errores al puerto {@code MotorDeRutas}. OSRM escribe las
 * coordenadas como longitud,latitud; ese orden no sale de este paquete.
 */
package com.promethea.atlas.waypoint.delivery.infrastructure.osrm;
