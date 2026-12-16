package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.telemetry.domain.Position;
import com.promethea.atlas.waypoint.telemetry.domain.VehiculoDesconocidoException;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class IngestaDeTelemetria {

    private final FlotaConocida flota;
    private final HistorialDePosiciones historial;

    public IngestaDeTelemetria(FlotaConocida flota, HistorialDePosiciones historial) {
        this.flota = flota;
        this.historial = historial;
    }

    public Mono<ResultadoDeIngesta> ingerir(Position position) {
        return flota.existe(position.vehicleId())
                .filter(existe -> existe)
                .switchIfEmpty(
                        Mono.error(() -> new VehiculoDesconocidoException(position.vehicleId())))
                .flatMap(existe -> historial.guardar(position))
                .map(nueva -> nueva ? ResultadoDeIngesta.ACEPTADA : ResultadoDeIngesta.DUPLICADA);
    }
}
