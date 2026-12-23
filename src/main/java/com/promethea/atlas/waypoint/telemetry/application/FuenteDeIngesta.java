package com.promethea.atlas.waypoint.telemetry.application;

/** Por cuál protocolo HTTP llegó una lectura; es el tag {@code fuente} de {@code ingesta.http}. */
public enum FuenteDeIngesta {
    OSMAND("osmand"),
    TRACCAR("traccar");

    private final String etiqueta;

    FuenteDeIngesta(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
