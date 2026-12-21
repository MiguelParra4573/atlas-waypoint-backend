package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.telemetry.domain.EventoDeFlota;
import com.promethea.atlas.waypoint.telemetry.domain.Position;
import com.promethea.atlas.waypoint.telemetry.domain.TipoDeEventoDeFlota;
import com.promethea.atlas.waypoint.telemetry.domain.VehiculoDesconocidoException;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class IngestaDeTelemetria {

    private final FlotaConocida flota;
    private final HistorialDePosiciones historial;
    private final UltimasPosiciones cache;
    private final EventosDeFlota eventos;

    public IngestaDeTelemetria(
            FlotaConocida flota,
            HistorialDePosiciones historial,
            UltimasPosiciones cache,
            EventosDeFlota eventos) {
        this.flota = flota;
        this.historial = historial;
        this.cache = cache;
        this.eventos = eventos;
    }

    public Mono<ResultadoDeIngesta> ingerir(Position position) {
        return flota.existe(position.vehicleId())
                .filter(existe -> existe)
                .switchIfEmpty(
                        Mono.error(() -> new VehiculoDesconocidoException(position.vehicleId())))
                .flatMap(existe -> historial.guardar(position))
                .flatMap(
                        nueva ->
                                nueva
                                        ? alDia(position).thenReturn(ResultadoDeIngesta.ACEPTADA)
                                        : Mono.just(ResultadoDeIngesta.DUPLICADA));
    }

    /**
     * Lleva una posición nueva del histórico a Redis y, si es la más reciente del vehículo, al
     * stream. Una más vieja se queda solo en el histórico (G-WPT-019).
     */
    private Mono<Void> alDia(Position position) {
        return cache.guardarSiEsMasNueva(UltimaPosicion.desde(position))
                .doOnNext(
                        masNueva -> {
                            if (masNueva) {
                                eventos.publicar(
                                        EventoDeFlota.nuevo(
                                                TipoDeEventoDeFlota.POSICION,
                                                position.vehicleId(),
                                                datos(position)));
                            }
                        })
                .then();
    }

    private static Map<String, Object> datos(Position position) {
        var datos = new HashMap<String, Object>();
        datos.put("ts", position.ts().toString());
        datos.put("lat", position.lat());
        datos.put("lon", position.lon());
        if (position.speedKmh() != null) {
            datos.put("speedKmh", position.speedKmh());
        }
        if (position.headingDeg() != null) {
            datos.put("headingDeg", position.headingDeg());
        }
        return datos;
    }
}
