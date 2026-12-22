package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import com.promethea.atlas.waypoint.telemetry.application.ConsultaDePosiciones;
import com.promethea.atlas.waypoint.telemetry.domain.Position;
import com.promethea.atlas.waypoint.telemetry.domain.RangoDeRecorrido;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Adaptador de lectura sobre {@link PositionRepository}. El recorrido filtra por {@code vehicle_id}
 * y {@code ts}, el índice único {@code uk_position_vehicle_ts}.
 */
@Component
public class ConsultaDePosicionesAdapter implements ConsultaDePosiciones {

    private final PositionRepository repositorio;

    public ConsultaDePosicionesAdapter(PositionRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Mono<Position> ultima(UUID vehicleId) {
        return repositorio.findFirstByVehicleIdOrderByTsDesc(vehicleId);
    }

    @Override
    public Flux<Position> recorrido(UUID vehicleId, RangoDeRecorrido rango, int limite) {
        return repositorio.findRecorrido(vehicleId, rango.desde(), rango.hasta(), limite);
    }
}
