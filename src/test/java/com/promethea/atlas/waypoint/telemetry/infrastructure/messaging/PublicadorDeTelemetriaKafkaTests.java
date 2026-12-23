package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.common.outbox.EnvioDeOutbox;
import com.promethea.atlas.waypoint.telemetry.application.TelemetriaProperties;
import com.promethea.atlas.waypoint.telemetry.domain.LecturaDeDispositivo;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class PublicadorDeTelemetriaKafkaTests {

    private final EnvioDeOutbox envio = mock(EnvioDeOutbox.class);
    private final JsonMapper json = JsonMapper.builder().build();
    private final PublicadorDeTelemetriaKafka publicador =
            new PublicadorDeTelemetriaKafka(
                    envio,
                    new TelemetriaProperties(
                            "telemetry.raw", "telemetry.dlt", 500, Duration.ZERO, Duration.ZERO),
                    json);

    @Test
    void publicaEnTelemetryRawConClaveVehicleIdYElContratoV1() {
        UUID vehiculo = UUID.randomUUID();
        when(envio.enviar(any(), any(), any(), any())).thenReturn(Mono.empty());
        LecturaDeDispositivo lectura =
                LecturaDeDispositivo.de(
                        Instant.parse("2026-12-20T10:00:00Z"), -12.05, -77.04, 36d, 90d, 5d);

        StepVerifier.create(publicador.publicar(vehiculo, lectura)).verifyComplete();

        ArgumentCaptor<String> cuerpo = ArgumentCaptor.forClass(String.class);
        verify(envio)
                .enviar(
                        eq("telemetry.raw"),
                        eq(vehiculo.toString()),
                        cuerpo.capture(),
                        any(UUID.class));
        JsonNode mensaje = json.readTree(cuerpo.getValue());
        assertThat(mensaje.propertyNames())
                .containsExactlyInAnyOrder(
                        "schemaVersion", "vehicleId", "ts", "lat", "lon", "speedKmh", "headingDeg");
        assertThat(mensaje.get("schemaVersion").asInt()).isEqualTo(1);
        assertThat(mensaje.get("vehicleId").asString()).isEqualTo(vehiculo.toString());
        assertThat(Instant.parse(mensaje.get("ts").asString()))
                .isEqualTo(Instant.parse("2026-12-20T10:00:00Z"));
        assertThat(mensaje.get("lat").asDouble()).isEqualTo(-12.05);
        assertThat(mensaje.get("lon").asDouble()).isEqualTo(-77.04);
        assertThat(mensaje.get("speedKmh").asDouble()).isEqualTo(36.0);
        assertThat(mensaje.get("headingDeg").asDouble()).isEqualTo(90.0);
    }
}
