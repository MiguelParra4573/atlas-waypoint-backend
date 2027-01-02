package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.delivery.application.JornadaDetallada;
import java.util.List;

/** Las jornadas creadas o ampliadas, por fecha y placa. */
public record WorkdayBulkResponse(List<WorkdayResponse> workdays) {

    static WorkdayBulkResponse desde(List<JornadaDetallada> jornadas) {
        return new WorkdayBulkResponse(jornadas.stream().map(WorkdayResponse::desde).toList());
    }
}
