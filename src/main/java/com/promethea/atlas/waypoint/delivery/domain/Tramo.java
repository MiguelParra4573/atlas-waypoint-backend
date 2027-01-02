package com.promethea.atlas.waypoint.delivery.domain;

/**
 * El camino por las calles entre dos puntos seguidos de una ruta.
 *
 * @param polilinea trazo en el formato de polilínea codificada, con 5 decimales
 */
public record Tramo(String polilinea, int metros, int segundos) {}
