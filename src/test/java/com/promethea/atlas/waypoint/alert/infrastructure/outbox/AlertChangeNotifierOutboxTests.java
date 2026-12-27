package com.promethea.atlas.waypoint.alert.infrastructure.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertStatus;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.common.outbox.OutboxMensaje;
import com.promethea.atlas.waypoint.common.outbox.OutboxStore;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class AlertChangeNotifierOutboxTests {

    private static final OffsetDateTime T0 = OffsetDateTime.parse("2026-12-15T10:00:00Z");

    private final OutboxStore outbox = mock(OutboxStore.class);
    private final JsonMapper json = JsonMapper.builder().build();
    private final AlertChangeNotifierOutbox notificador =
            new AlertChangeNotifierOutbox(outbox, json);

    private final UUID vehicleId = UUID.randomUUID();
    private final Alert activa =
            new Alert(
                    UUID.randomUUID(),
                    vehicleId,
                    null,
                    AlertType.SPEEDING,
                    AlertSeverity.HIGH,
                    AlertStatus.ACTIVE,
                    T0,
                    T0,
                    null,
                    null,
                    null,
                    null,
                    null);

    private OutboxMensaje registrada(Alert alerta) {
        when(outbox.registrar(any())).thenReturn(Mono.empty());
        StepVerifier.create(notificador.cambio(alerta)).verifyComplete();
        var captor = ArgumentCaptor.forClass(OutboxMensaje.class);
        verify(outbox).registrar(captor.capture());
        return captor.getValue();
    }

    @Test
    void laAlertaNuevaEscribeAlertCreadaConClaveVehicleId() {
        OutboxMensaje mensaje = registrada(activa);

        assertThat(mensaje.aggregateType()).isEqualTo("ALERT");
        assertThat(mensaje.aggregateId()).isEqualTo(activa.id());
        assertThat(mensaje.eventType()).isEqualTo("ALERT_CREATED");
        assertThat(mensaje.messageKey()).isEqualTo(vehicleId.toString());
    }

    @Test
    void elEstadoDeLaAlertaDecideElTipoDeEvento() {
        assertThat(AlertaEvento.tipoDeEvento(AlertStatus.ACTIVE)).isEqualTo("ALERT_CREATED");
        assertThat(AlertaEvento.tipoDeEvento(AlertStatus.ACKNOWLEDGED))
                .isEqualTo("ALERT_ACKNOWLEDGED");
        assertThat(AlertaEvento.tipoDeEvento(AlertStatus.RESOLVED)).isEqualTo("ALERT_RESOLVED");
    }

    @Test
    void elPayloadLlevaLosCamposDelContratoSinPlaca() {
        UUID usuario = UUID.randomUUID();
        OutboxMensaje mensaje = registrada(activa.reconocida(usuario, T0.plusMinutes(1)));

        JsonNode nodo = json.readTree(mensaje.payload());
        assertThat(nodo.get("schemaVersion").asInt()).isEqualTo(3);
        assertThat(nodo.get("eventType").stringValue()).isEqualTo("ALERT_ACKNOWLEDGED");
        assertThat(nodo.get("id").stringValue()).isEqualTo(activa.id().toString());
        assertThat(nodo.get("vehicleId").stringValue()).isEqualTo(vehicleId.toString());
        assertThat(nodo.get("type").stringValue()).isEqualTo("SPEEDING");
        assertThat(nodo.get("severity").stringValue()).isEqualTo("HIGH");
        assertThat(nodo.get("status").stringValue()).isEqualTo("ACKNOWLEDGED");
        assertThat(nodo.get("acknowledgedBy").stringValue()).isEqualTo(usuario.toString());
        assertThat(nodo.get("deliveryId").isNull()).isTrue();
        assertThat(nodo.get("resolvedAt").isNull()).isTrue();
        assertThat(nodo.has("plate")).isFalse();
        assertThat(OffsetDateTime.parse(nodo.get("triggeredAt").stringValue())).isEqualTo(T0);
    }

    @Test
    void siElRegistroFallaElErrorSale() {
        when(outbox.registrar(any())).thenReturn(Mono.error(new IllegalStateException("insert")));

        StepVerifier.create(notificador.cambio(activa))
                .expectError(IllegalStateException.class)
                .verify();
    }

    @Test
    void unaAlertaSinGuardarNoSeRegistra() {
        Alert sinId = Alert.nueva(vehicleId, AlertType.SPEEDING, AlertSeverity.HIGH);

        StepVerifier.create(notificador.cambio(sinId))
                .expectError(NullPointerException.class)
                .verify();

        verify(outbox, never()).registrar(any());
    }
}
