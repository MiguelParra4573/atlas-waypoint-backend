package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.fleet.application.VehiculoConConductor;
import java.util.List;

public record JornadaEnLista(
        ResumenDeJornada resumen,
        VehiculoConConductor vehiculo,
        List<ProblemaDeJornada> problemas) {}
