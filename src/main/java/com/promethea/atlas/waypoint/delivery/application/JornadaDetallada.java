package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.Workday;
import com.promethea.atlas.waypoint.fleet.application.VehiculoConConductor;
import java.util.List;

/** Una jornada completa con lo que no es suyo: el vehículo y el nombre actual de su centro. */
public record JornadaDetallada(
        Workday jornada,
        VehiculoConConductor vehiculo,
        String centerName,
        List<ProblemaDeJornada> problemas) {}
