package com.promethea.atlas.waypoint.telemetry.application;

import java.util.List;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class SnapshotDeFlota {

    private final UltimasPosiciones cache;
    private final ReconstruccionDeUltimas reconstruccion;

    public SnapshotDeFlota(UltimasPosiciones cache, ReconstruccionDeUltimas reconstruccion) {
        this.cache = cache;
        this.reconstruccion = reconstruccion;
    }

    public Mono<List<UltimaPosicion>> snapshot() {
        return cache.todas()
                .collectList()
                .flatMap(
                        lista -> lista.isEmpty() ? reconstruccion.reconstruir() : Mono.just(lista));
    }
}
