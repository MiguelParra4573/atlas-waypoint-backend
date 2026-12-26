package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import com.promethea.atlas.waypoint.common.outbox.EnvioDeOutbox;
import com.promethea.atlas.waypoint.telemetry.application.PublicadorDeTelemetria;
import com.promethea.atlas.waypoint.telemetry.application.TelemetriaProperties;
import com.promethea.atlas.waypoint.telemetry.domain.LecturaDeDispositivo;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publica en {@code telemetry.raw} con el mismo productor que el relé del outbox ({@link
 * EnvioDeOutbox}): clave {@code vehicleId}, cuerpo del contrato v1 y cabecera {@code eventId}.
 */
@Component
public class PublicadorDeTelemetriaKafka implements PublicadorDeTelemetria {

    private final EnvioDeOutbox envio;
    private final TelemetriaProperties propiedades;
    private final JsonMapper json;

    public PublicadorDeTelemetriaKafka(
            EnvioDeOutbox envio, TelemetriaProperties propiedades, JsonMapper json) {
        this.envio = envio;
        this.propiedades = propiedades;
        this.json = json;
    }

    @Override
    public Mono<Void> publicar(UUID vehicleId, LecturaDeDispositivo lectura) {
        return Mono.defer(
                () ->
                        envio.enviar(
                                propiedades.topic(),
                                vehicleId.toString(),
                                json.writeValueAsString(aEvento(vehicleId, lectura)),
                                UUID.randomUUID()));
    }

    static TelemetryEvent aEvento(UUID vehicleId, LecturaDeDispositivo lectura) {
        return new TelemetryEvent(
                TelemetryEvent.VERSION_SOPORTADA,
                vehicleId,
                lectura.ts(),
                lectura.lat(),
                lectura.lon(),
                lectura.speedKmh(),
                lectura.headingDeg());
    }
}
