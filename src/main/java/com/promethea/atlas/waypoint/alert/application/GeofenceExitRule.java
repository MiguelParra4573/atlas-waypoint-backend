package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Candidata;
import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Regla {@code GEOFENCE_EXIT}: el punto cae fuera de todas las geocercas del vehículo. Sin estado:
 * es función de la posición y de los polígonos. Un vehículo sin geocercas no se evalúa.
 */
@Component
public class GeofenceExitRule implements AlertRule {

    private final ZonasDelVehiculo zonas;

    public GeofenceExitRule(ZonasDelVehiculo zonas) {
        this.zonas = zonas;
    }

    @Override
    public AlertType tipo() {
        return AlertType.GEOFENCE_EXIT;
    }

    /** Cesa al volver dentro de alguna geocerca, o si el vehículo ya no tiene ninguna. */
    @Override
    public Mono<Boolean> cesa(PosicionEvaluada posicion) {
        return zonas.situacion(posicion.vehicleId(), posicion.punto())
                .map(situacion -> !situacion.tieneZonas() || situacion.dentro());
    }

    @Override
    public Mono<Candidata> evaluar(PosicionEvaluada posicion) {
        return zonas.situacion(posicion.vehicleId(), posicion.punto())
                .filter(situacion -> situacion.tieneZonas() && !situacion.dentro())
                .map(
                        situacion ->
                                Candidata.de(posicion.vehicleId(), tipo())
                                        .conMotivo(
                                                MotivoDeAlerta.en(posicion.punto())
                                                        .conZona(situacion.zona())));
    }
}
