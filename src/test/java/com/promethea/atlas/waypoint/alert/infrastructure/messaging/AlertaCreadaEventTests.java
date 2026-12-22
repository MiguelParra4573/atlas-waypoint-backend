package com.promethea.atlas.waypoint.alert.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.application.AlertasProperties;
import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertStatus;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import reactor.test.StepVerifier;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** El cuerpo y la clave del mensaje, sin broker: el KafkaTemplate es un doble. */
class AlertaCreadaEventTests {

    private static final OffsetDateTime AHORA = OffsetDateTime.parse("2026-12-15T10:00:00Z");

    private final JsonMapper json = JsonMapper.builder().build();

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);

    private final KafkaPublicadorDeAlertas publicador =
            new KafkaPublicadorDeAlertas(
                    kafka,
                    json,
                    new AlertasProperties(null, null, null, Map.of(), "alerts.events"));

    private static Alert guardada(UUID vehicleId, AlertType tipo, UUID deliveryId) {
        return new Alert(
                UUID.randomUUID(),
                vehicleId,
                deliveryId,
                tipo,
                AlertSeverity.HIGH,
                AlertStatus.ACTIVE,
                AHORA,
                AHORA,
                null,
                null,
                null);
    }

    private JsonNode publicarYLeer(Alert alerta) {
        when(kafka.send(any(String.class), any(String.class), any(String.class)))
                .thenReturn(CompletableFuture.completedFuture(null));
        StepVerifier.create(publicador.publicar(alerta)).verifyComplete();
        var cuerpo = ArgumentCaptor.forClass(String.class);
        verify(kafka)
                .send(eq("alerts.events"), eq(alerta.vehicleId().toString()), cuerpo.capture());
        return json.readTree(cuerpo.getValue());
    }

    @Test
    void publicaConLaClaveVehicleIdYElTopicConfigurado() {
        Alert alerta = guardada(UUID.randomUUID(), AlertType.SPEEDING, null);

        JsonNode cuerpo = publicarYLeer(alerta);

        assertThat(cuerpo.get("vehicleId").asString()).isEqualTo(alerta.vehicleId().toString());
    }

    @Test
    void elCuerpoDeUnaAlertaDeEntregaCumpleElContrato() {
        UUID entrega = UUID.randomUUID();
        Alert alerta = guardada(UUID.randomUUID(), AlertType.DELIVERY_DELAYED, entrega);

        JsonNode cuerpo = publicarYLeer(alerta);

        assertThat(cuerpo.propertyNames())
                .containsExactlyInAnyOrder(
                        "schemaVersion",
                        "alertId",
                        "vehicleId",
                        "type",
                        "severity",
                        "triggeredAt",
                        "deliveryId");
        assertThat(cuerpo.get("schemaVersion").asInt()).isEqualTo(1);
        assertThat(cuerpo.get("alertId").asString()).isEqualTo(alerta.id().toString());
        assertThat(cuerpo.get("type").asString()).isEqualTo("DELIVERY_DELAYED");
        assertThat(cuerpo.get("severity").asString()).isEqualTo("HIGH");
        assertThat(OffsetDateTime.parse(cuerpo.get("triggeredAt").asString())).isEqualTo(AHORA);
        assertThat(cuerpo.get("deliveryId").asString()).isEqualTo(entrega.toString());
    }

    @Test
    void sinEntregaElDeliveryIdVaNulo() {
        JsonNode cuerpo = publicarYLeer(guardada(UUID.randomUUID(), AlertType.SPEEDING, null));

        assertThat(cuerpo.has("deliveryId")).isTrue();
        assertThat(cuerpo.get("deliveryId").isNull()).isTrue();
    }

    @Test
    void siKafkaFallaElErrorSale() {
        when(kafka.send(any(String.class), any(String.class), any(String.class)))
                .thenReturn(
                        CompletableFuture.failedFuture(new IllegalStateException("sin broker")));

        StepVerifier.create(
                        publicador.publicar(guardada(UUID.randomUUID(), AlertType.SPEEDING, null)))
                .expectError(IllegalStateException.class)
                .verify();
    }
}
