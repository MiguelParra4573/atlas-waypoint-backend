package com.promethea.atlas.waypoint.place.application;

/**
 * Un punto del catálogo para una dirección escrita.
 *
 * @param text el lugar encontrado, con su parroquia
 */
public record AddressLocation(double lat, double lon, String text) {}
