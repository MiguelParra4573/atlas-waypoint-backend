package com.promethea.atlas.waypoint.delivery.infrastructure.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.common.outbox.OutboxMensaje;
import com.promethea.atlas.waypoint.common.outbox.OutboxStore;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import com.promethea.atlas.waypoint.delivery.domain.FailureReason;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class DeliveryChangeNotifierOutboxTests {

    private static final OffsetDateTime T0 = OffsetDateTime.parse("2026-12-15T10:00:00Z");

    private final OutboxStore outbox = mock(OutboxStore.class);
    private final JsonMapper json = JsonMapper.builder().build();
    private final DeliveryChangeNotifierOutbox notificador =
            new DeliveryChangeNotifierOutbox(outbox, json);

    private final UUID vehiculo = UUID.randomUUID();

    private Delivery guardada(UUID id, UUID vehicleId) {
        Delivery base =
                Delivery.nueva(UUID.randomUUID(), UUID.randomUUID(), T0, T0.plusHours(2))
                        .conCarga(500);
        Delivery asignada = vehicleId == null ? base : base.asignadaA(vehicleId);
        return new Delivery(
                id,
                asignada.vehicleId(),
                asignada.originLocationId(),
                asignada.destinationLocationId(),
                asignada.plannedStart(),
                asignada.plannedEnd(),
                asignada.cargoKg(),
                asignada.status(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
    }

    private OutboxMensaje registrada(Delivery entrega) {
        when(outbox.registrar(any())).thenReturn(Mono.empty());
        StepVerifier.create(notificador.cambio(entrega)).verifyComplete();
        var captor = ArgumentCaptor.forClass(OutboxMensaje.class);
        verify(outbox).registrar(captor.capture());
        return captor.getValue();
    }

    @Test
    void usaElVehiculoComoClaveYLosCamposDeLaRespuesta() {
        UUID id = UUID.randomUUID();
        Delivery entrega = guardada(id, vehiculo).enTransito(T0.plusMinutes(5));
        OutboxMensaje mensaje = registrada(entrega);

        assertThat(mensaje.aggregateType()).isEqualTo("DELIVERY");
        assertThat(mensaje.aggregateId()).isEqualTo(id);
        assertThat(mensaje.eventType()).isEqualTo("DELIVERY_STATUS_CHANGED");
        assertThat(mensaje.messageKey()).isEqualTo(vehiculo.toString());

        JsonNode nodo = json.readTree(mensaje.payload());
        assertThat(nodo.get("schemaVersion").asInt()).isEqualTo(2);
        assertThat(nodo.get("id").stringValue()).isEqualTo(id.toString());
        assertThat(nodo.get("vehicleId").stringValue()).isEqualTo(vehiculo.toString());
        assertThat(nodo.get("status").stringValue()).isEqualTo("IN_TRANSIT");
        assertThat(nodo.get("originLocationId").stringValue())
                .isEqualTo(entrega.originLocationId().toString());
        assertThat(nodo.get("cargoKg").asInt()).isEqualTo(500);
        assertThat(nodo.get("actualArrivalAt").isNull()).isTrue();
        assertThat(nodo.get("failureReason").isNull()).isTrue();
        assertThat(OffsetDateTime.parse(nodo.get("plannedEnd").stringValue()))
                .isEqualTo(T0.plusHours(2));
    }

    @Test
    void laNoEntregadaLlevaSuMotivoYCumpleElContrato() throws Exception {
        Delivery entrega =
                guardada(UUID.randomUUID(), vehiculo)
                        .enTransito(T0.plusMinutes(5))
                        .noEntregada(FailureReason.REJECTED);

        JsonNode mensaje = json.readTree(registrada(entrega).payload());
        JsonNode contrato =
                json.readTree(
                        Files.readString(
                                Path.of("contracts/events/delivery/deliveries.events.v2.json")));

        assertThat(mensaje.get("status").stringValue()).isEqualTo("NOT_DELIVERED");
        assertThat(mensaje.get("failureReason").stringValue()).isEqualTo("REJECTED");
        assertThat(mensaje.propertyNames())
                .containsExactlyInAnyOrderElementsOf(contrato.get("properties").propertyNames());
        assertThat(contrato.get("required").valueStream().map(JsonNode::stringValue))
                .containsExactlyInAnyOrderElementsOf(mensaje.propertyNames());
        assertThat(contrato.get("properties").get("status").get("enum").valueStream())
                .extracting(JsonNode::stringValue)
                .containsExactlyInAnyOrderElementsOf(
                        Arrays.stream(DeliveryStatus.values()).map(Enum::name).toList());
        assertThat(
                        contrato.get("properties")
                                .get("failureReason")
                                .get("enum")
                                .valueStream()
                                .filter(valor -> !valor.isNull()))
                .extracting(JsonNode::stringValue)
                .containsExactlyElementsOf(
                        Arrays.stream(FailureReason.values()).map(Enum::name).toList());
    }

    @Test
    void sinVehiculoLaClaveEsElIdDeLaEntrega() {
        UUID id = UUID.randomUUID();
        OutboxMensaje mensaje = registrada(guardada(id, null));

        assertThat(mensaje.messageKey()).isEqualTo(id.toString());
        assertThat(json.readTree(mensaje.payload()).get("vehicleId").isNull()).isTrue();
    }
}
