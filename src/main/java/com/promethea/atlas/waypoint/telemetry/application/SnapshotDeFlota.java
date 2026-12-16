package com.promethea.atlas.waypoint.telemetry.application;

import java.util.List;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class SnapshotDeFlota {

    private final UltimasPosiciones cache;
    private final UltimasDelHistorial historial;

    public SnapshotDeFlota(UltimasPosiciones cache, UltimasDelHistorial historial) {
        this.cache = cache;
        this.historial = historial;
    }

    public Mono<List<UltimaPosicion>> snapshot() {
        return cache.todas()
                .collectList()
                .flatMap(lista -> lista.isEmpty() ? reconstruir() : Mono.just(lista));
    }

    private Mono<List<UltimaPosicion>> reconstruir() {
        return historial
                .ultimaPorVehiculo()
                .collectList()
                .flatMap(lista -> cache.guardarTodas(lista).thenReturn(lista));
    }
}
