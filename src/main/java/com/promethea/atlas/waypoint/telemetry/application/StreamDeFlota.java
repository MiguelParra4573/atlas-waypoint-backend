package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.telemetry.domain.EventoDeFlota;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

@Service
public class StreamDeFlota {

    private final EventosDeFlota eventosDeFlota;

    public StreamDeFlota(EventosDeFlota eventosDeFlota) {
        this.eventosDeFlota = eventosDeFlota;
    }

    public Flux<EventoDeFlota> abrir(@Nullable Long ultimoId) {
        Flux<EventoDeFlota> eventos = this.eventosDeFlota.suscribir(ultimoId);
        return degradar(eventos);
    }

    Flux<EventoDeFlota> degradar(Flux<EventoDeFlota> eventos) {
        return eventos.onBackpressureLatest();
    }
}
