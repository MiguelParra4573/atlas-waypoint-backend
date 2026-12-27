package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.fleet.application.FuenteDeSenal;

/** Por cuál protocolo HTTP llegó una lectura; es el tag {@code fuente} de {@code ingesta.http}. */
public enum FuenteDeIngesta {
    OSMAND("osmand", FuenteDeSenal.CELULAR),
    TRACCAR("traccar", FuenteDeSenal.TRACCAR);

    private final String etiqueta;
    private final FuenteDeSenal senal;

    FuenteDeIngesta(String etiqueta, FuenteDeSenal senal) {
        this.etiqueta = etiqueta;
        this.senal = senal;
    }

    public String etiqueta() {
        return etiqueta;
    }

    /** Cómo se muestra en la última señal del dispositivo. */
    public FuenteDeSenal senal() {
        return senal;
    }
}
