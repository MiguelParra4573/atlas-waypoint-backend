package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import com.promethea.atlas.waypoint.telemetry.application.UltimaPosicion;
import com.promethea.atlas.waypoint.telemetry.application.UltimasDelHistorial;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

@Component
public class UltimasDelHistorialAdapter implements UltimasDelHistorial {

    private final PositionRepository repositorio;

    public UltimasDelHistorialAdapter(PositionRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Flux<UltimaPosicion> ultimaPorVehiculo() {
        return repositorio.findUltimaPorVehiculo().map(UltimaPosicion::desde);
    }
}
