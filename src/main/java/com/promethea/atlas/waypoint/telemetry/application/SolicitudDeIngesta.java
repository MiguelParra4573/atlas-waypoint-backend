package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.telemetry.domain.LecturaDeDispositivo;

/** Lo que un protocolo HTTP ya tradujo: el identificador del dispositivo y su lectura. */
public record SolicitudDeIngesta(String imei, LecturaDeDispositivo lectura) {}
