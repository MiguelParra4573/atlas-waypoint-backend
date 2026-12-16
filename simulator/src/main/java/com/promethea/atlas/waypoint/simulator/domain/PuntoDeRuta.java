package com.promethea.atlas.waypoint.simulator.domain;

/** Un punto de una ruta, en grados decimales. Es {@code route_point} del backend sin su id. */
public record PuntoDeRuta(double lat, double lon) {}
