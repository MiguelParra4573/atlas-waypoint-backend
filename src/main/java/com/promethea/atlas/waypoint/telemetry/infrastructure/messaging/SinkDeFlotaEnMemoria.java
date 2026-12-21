package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import com.promethea.atlas.waypoint.telemetry.application.EventosDeFlota;
import com.promethea.atlas.waypoint.telemetry.domain.EventoDeFlota;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

@Component
public class SinkDeFlotaEnMemoria implements EventosDeFlota {

    static final Duration VENTANA = Duration.ofSeconds(30);

    private final Sinks.Many<EventoDeFlota> sink;
    private final AtomicLong ultimoId = new AtomicLong();

    @Autowired
    public SinkDeFlotaEnMemoria() {
        this(VENTANA);
    }

    SinkDeFlotaEnMemoria(Duration ventana) {
        this.sink = Sinks.many().replay().limit(ventana);
    }

    @Override
    public synchronized void publicar(EventoDeFlota evento) {
        EventoDeFlota conId = evento.conId(ultimoId.incrementAndGet());
        sink.tryEmitNext(conId);
    }

    @Override
    public Flux<EventoDeFlota> suscribir(@Nullable Long ultimoId) {
        long desde = ultimoId != null ? ultimoId : this.ultimoId.get();
        return sink.asFlux().filter(evento -> evento.id() > desde);
    }
}
