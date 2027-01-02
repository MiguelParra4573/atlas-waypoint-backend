package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.telemetry.application.EmpujeDeCambios;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import tools.jackson.databind.json.JsonMapper;

class CambiosDelNegocioConsumerTests {

    private final EmpujeDeCambios empuje = mock(EmpujeDeCambios.class);
    private final CambiosDelNegocioConsumer consumidor =
            new CambiosDelNegocioConsumer(empuje, JsonMapper.builder().build());

    private final UUID vehicleId = UUID.randomUUID();
    private final UUID alertId = UUID.randomUUID();

    private String mensajeDeAlerta(int version, String vehiculo) {
        return """
        {"schemaVersion":%d,"eventType":"ALERT_CREATED","id":"%s","vehicleId":%s,
         "deliveryId":null,"type":"SPEEDING","severity":"HIGH","status":"ACTIVE",
         "triggeredAt":"2026-12-15T10:00:00Z","lastSeenAt":"2026-12-15T10:00:00Z",
         "acknowledgedBy":null,"acknowledgedAt":null,"resolvedAt":null}
        """
                .formatted(version, alertId, vehiculo == null ? "null" : "\"" + vehiculo + "\"");
    }

    private static ConsumerRecord<String, String> registro(
            String topic, String valor, String eventId) {
        ConsumerRecord<String, String> registro = new ConsumerRecord<>(topic, 0, 0L, "k", valor);
        if (eventId != null) {
            registro.headers().add("eventId", eventId.getBytes(StandardCharsets.UTF_8));
        }
        return registro;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> datosEmpujados() {
        var captor = ArgumentCaptor.forClass(Map.class);
        verify(empuje).alerta(any(), captor.capture());
        return captor.getValue();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> datosEmpujadosDeEntrega() {
        var captor = ArgumentCaptor.forClass(Map.class);
        verify(empuje).entrega(any(), captor.capture());
        return captor.getValue();
    }

    @Test
    void laAlertaSeEmpujaConExactamenteLosCamposDelContrato() {
        when(empuje.alerta(any(), any())).thenReturn(Mono.empty());

        StepVerifier.create(
                        consumidor.alerta(
                                registro(
                                        "alerts.events",
                                        mensajeDeAlerta(2, vehicleId.toString()),
                                        "e1")))
                .verifyComplete();

        verify(empuje).alerta(any(), any());
        Map<String, Object> datos = datosEmpujados();
        assertThat(List.copyOf(datos.keySet()))
                .containsExactlyElementsOf(
                        java.util.stream.Stream.concat(
                                        java.util.stream.Stream.of("schemaVersion"),
                                        CambiosDelNegocioConsumer.CAMPOS_ALERTA.stream())
                                .toList());
        assertThat(datos.get("schemaVersion")).isEqualTo(1);
        assertThat(datos.get("id")).isEqualTo(alertId.toString());
        assertThat(datos.get("status")).isEqualTo("ACTIVE");
        assertThat(datos.get("deliveryId")).isNull();
        assertThat(datos).doesNotContainKey("eventType");
    }

    @Test
    void elMismoEventIdNoSeEmiteDosVeces() {
        when(empuje.alerta(any(), any())).thenReturn(Mono.empty());
        var mensaje = mensajeDeAlerta(2, vehicleId.toString());

        StepVerifier.create(consumidor.alerta(registro("alerts.events", mensaje, "e1")))
                .verifyComplete();
        StepVerifier.create(consumidor.alerta(registro("alerts.events", mensaje, "e1")))
                .verifyComplete();
        StepVerifier.create(consumidor.alerta(registro("alerts.events", mensaje, "e2")))
                .verifyComplete();

        verify(empuje, times(2)).alerta(any(), any());
    }

    @Test
    void jsonInvalidoSeDescartaSinError() {
        StepVerifier.create(consumidor.alerta(registro("alerts.events", "{no es json", "e1")))
                .verifyComplete();

        verify(empuje, never()).alerta(any(), any());
    }

    @Test
    void versionDesconocidaSeDescarta() {
        StepVerifier.create(
                        consumidor.alerta(
                                registro(
                                        "alerts.events",
                                        mensajeDeAlerta(1, vehicleId.toString()),
                                        "e1")))
                .verifyComplete();

        verify(empuje, never()).alerta(any(), any());
    }

    @Test
    void laVersionTresTambienSeEmpujaConElTipoNuevo() {
        when(empuje.alerta(any(), any())).thenReturn(Mono.empty());
        String mensaje =
                mensajeDeAlerta(3, vehicleId.toString()).replace("SPEEDING", "PICO_Y_PLACA");

        StepVerifier.create(consumidor.alerta(registro("alerts.events", mensaje, "e1")))
                .verifyComplete();

        assertThat(datosEmpujados().get("type")).isEqualTo("PICO_Y_PLACA");
    }

    @Test
    void laVersionCuatroLlevaLaRegla() {
        when(empuje.alerta(any(), any())).thenReturn(Mono.empty());
        UUID regla = UUID.randomUUID();
        String mensaje =
                mensajeDeAlerta(4, vehicleId.toString())
                        .replace("SPEEDING", "ZONE_ENTRY")
                        .replace(
                                "\"resolvedAt\":null",
                                "\"resolvedAt\":null,\"ruleId\":\"%s\",\"ruleName\":\"Puerto\""
                                        .formatted(regla));

        StepVerifier.create(consumidor.alerta(registro("alerts.events", mensaje, "e1")))
                .verifyComplete();

        Map<String, Object> datos = datosEmpujados();
        assertThat(datos.get("type")).isEqualTo("ZONE_ENTRY");
        assertThat(datos.get("ruleId")).isEqualTo(regla.toString());
        assertThat(datos.get("ruleName")).isEqualTo("Puerto");
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3})
    void unMensajeAnteriorSaleConLaReglaNula(int version) {
        when(empuje.alerta(any(), any())).thenReturn(Mono.empty());

        StepVerifier.create(
                        consumidor.alerta(
                                registro(
                                        "alerts.events",
                                        mensajeDeAlerta(version, vehicleId.toString()),
                                        "e1")))
                .verifyComplete();

        Map<String, Object> datos = datosEmpujados();
        assertThat(datos).containsKeys("ruleId", "ruleName");
        assertThat(datos.get("ruleId")).isNull();
        assertThat(datos.get("ruleName")).isNull();
    }

    @Test
    void sinVehiculoNoHayAQuienEmpujar() {
        StepVerifier.create(
                        consumidor.alerta(
                                registro("alerts.events", mensajeDeAlerta(2, null), "e1")))
                .verifyComplete();

        verify(empuje, never()).alerta(any(), any());
    }

    @Test
    void laEntregaSeEmpujaConLosCamposDeDeliveryResponse() {
        when(empuje.entrega(any(), any())).thenReturn(Mono.empty());
        String mensaje =
                """
                {"schemaVersion":1,"eventType":"DELIVERY_STATUS_CHANGED","id":"%s","vehicleId":"%s",
                 "status":"DELAYED","originLocationId":"%s","destinationLocationId":"%s",
                 "plannedStart":"2026-12-15T08:00:00Z","plannedEnd":"2026-12-15T10:00:00Z",
                 "cargoKg":500,"actualArrivalAt":null}
                """
                        .formatted(
                                UUID.randomUUID(), vehicleId, UUID.randomUUID(), UUID.randomUUID());

        StepVerifier.create(consumidor.entrega(registro("deliveries.events", mensaje, "e1")))
                .verifyComplete();

        verify(empuje).entrega(any(), any());
        Map<String, Object> datos = datosEmpujadosDeEntrega();
        assertThat(datos.get("schemaVersion")).isEqualTo(1);
        assertThat(datos.get("status")).isEqualTo("DELAYED");
        assertThat(datos.get("cargoKg")).isEqualTo(500);
        assertThat(datos).containsKey("actualArrivalAt");
        // Un mensaje de la versión 1 no trae motivo.
        assertThat(datos).containsEntry("failureReason", null);
        assertThat(List.copyOf(datos.keySet()))
                .containsExactlyElementsOf(
                        java.util.stream.Stream.concat(
                                        java.util.stream.Stream.of("schemaVersion"),
                                        CambiosDelNegocioConsumer.CAMPOS_ENTREGA.stream())
                                .toList());
    }

    @Test
    void laEntregaDeLaVersionDosLlevaElMotivoDeLaNoEntrega() {
        when(empuje.entrega(any(), any())).thenReturn(Mono.empty());
        String mensaje =
                """
                {"schemaVersion":2,"eventType":"DELIVERY_STATUS_CHANGED","id":"%s","vehicleId":"%s",
                 "status":"NOT_DELIVERED","originLocationId":"%s","destinationLocationId":"%s",
                 "plannedStart":"2026-12-15T08:00:00Z","plannedEnd":"2026-12-15T10:00:00Z",
                 "cargoKg":500,"actualArrivalAt":null,"failureReason":"DAMAGED"}
                """
                        .formatted(
                                UUID.randomUUID(), vehicleId, UUID.randomUUID(), UUID.randomUUID());

        StepVerifier.create(consumidor.entrega(registro("deliveries.events", mensaje, "e1")))
                .verifyComplete();

        Map<String, Object> datos = datosEmpujadosDeEntrega();
        assertThat(datos.get("schemaVersion")).isEqualTo(1);
        assertThat(datos.get("status")).isEqualTo("NOT_DELIVERED");
        assertThat(datos.get("failureReason")).isEqualTo("DAMAGED");
    }

    @Test
    void laVersionCincoLlevaElMotivo() {
        when(empuje.alerta(any(), any())).thenReturn(Mono.empty());
        String mensaje =
                mensajeDeAlerta(5, vehicleId.toString())
                        .replace(
                                "\"resolvedAt\":null",
                                "\"resolvedAt\":null,\"ruleId\":null,\"ruleName\":null,"
                                        + "\"measuredValue\":112.5,\"thresholdValue\":80,"
                                        + "\"zoneName\":\"Centro\",\"lat\":-0.18,\"lon\":-78.48");

        StepVerifier.create(consumidor.alerta(registro("alerts.events", mensaje, "e1")))
                .verifyComplete();

        Map<String, Object> datos = datosEmpujados();
        assertThat(datos.get("measuredValue")).isEqualTo(112.5);
        assertThat(datos.get("thresholdValue")).isEqualTo(80);
        assertThat(datos.get("zoneName")).isEqualTo("Centro");
        assertThat(datos.get("lat")).isEqualTo(-0.18);
        assertThat(datos.get("lon")).isEqualTo(-78.48);
    }

    @Test
    void unMensajeDeLaVersionCuatroSaleSinMotivo() {
        when(empuje.alerta(any(), any())).thenReturn(Mono.empty());

        StepVerifier.create(
                        consumidor.alerta(
                                registro(
                                        "alerts.events",
                                        mensajeDeAlerta(4, vehicleId.toString()),
                                        "e1")))
                .verifyComplete();

        Map<String, Object> datos = datosEmpujados();
        assertThat(datos).containsKeys("measuredValue", "thresholdValue", "zoneName", "lat", "lon");
        assertThat(datos.get("measuredValue")).isNull();
        assertThat(datos.get("lat")).isNull();
    }
}
