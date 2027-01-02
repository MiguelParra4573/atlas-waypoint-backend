package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import com.promethea.atlas.waypoint.telemetry.application.EmpujeDeCambios;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Consumidor de {@code alerts.events} y {@code deliveries.events} para el stream SSE (T01,
 * G-WPT-022 y G-WPT-023). Cada instancia lee con su propio grupo y desde el final del topic: todas
 * deben ver todos los eventos para empujarlos a sus clientes, y lo que pasó antes de arrancar lo
 * recupera el navegador con el snapshot.
 *
 * <p>Los mensajes con JSON inválido, versión de esquema desconocida o sin {@code vehicleId} se
 * descartan con un aviso en el log: no son reintentables y no deben ir a {@code telemetry.dlt}.
 * Idempotente por la cabecera {@code eventId}: un evento repetido por la entrega al menos una vez
 * no se emite dos veces.
 */
@Component
public class CambiosDelNegocioConsumer {

    private static final Logger LOG = LoggerFactory.getLogger(CambiosDelNegocioConsumer.class);

    /**
     * Versiones del mensaje de {@code alerts.events} que entiende este consumidor. La 3 solo añade
     * un tipo de alerta; la 4 añade dos tipos y la regla ({@code ruleId} y {@code ruleName}); la 5,
     * el motivo ({@code measuredValue}, {@code thresholdValue}, {@code zoneName}, {@code lat} y
     * {@code lon}). Lo que un mensaje anterior no trae sale nulo.
     */
    static final Set<Integer> VERSIONES_ALERTA = Set.of(2, 3, 4, 5);

    /**
     * Versiones del mensaje de {@code deliveries.events} que entiende este consumidor. La 2 añade
     * el estado {@code NOT_DELIVERED} y su motivo ({@code failureReason}), que en la 1 sale nulo.
     */
    static final Set<Integer> VERSIONES_ENTREGA = Set.of(1, 2);

    /** Versión del {@code data} que se emite por SSE. */
    static final int VERSION_SSE = 1;

    /** Campos del evento {@code alert}, sin la placa, que agrega {@code EmpujeDeCambios}. */
    static final List<String> CAMPOS_ALERTA =
            List.of(
                    "id",
                    "vehicleId",
                    "deliveryId",
                    "type",
                    "severity",
                    "status",
                    "triggeredAt",
                    "lastSeenAt",
                    "acknowledgedBy",
                    "acknowledgedAt",
                    "resolvedAt",
                    "ruleId",
                    "ruleName",
                    "measuredValue",
                    "thresholdValue",
                    "zoneName",
                    "lat",
                    "lon");

    static final List<String> CAMPOS_ENTREGA =
            List.of(
                    "id",
                    "vehicleId",
                    "status",
                    "originLocationId",
                    "destinationLocationId",
                    "plannedStart",
                    "plannedEnd",
                    "cargoKg",
                    "actualArrivalAt",
                    "failureReason");

    private static final String CABECERA_EVENT_ID = "eventId";
    private static final TypeReference<Map<String, Object>> MAPA = new TypeReference<>() {};

    private final EmpujeDeCambios empuje;
    private final JsonMapper json;
    private final DeduplicadorDeEventos vistos = new DeduplicadorDeEventos(10_000);

    public CambiosDelNegocioConsumer(EmpujeDeCambios empuje, JsonMapper json) {
        this.empuje = empuje;
        this.json = json;
    }

    @KafkaListener(
            topics = "${waypoint.outbox.topic-alertas}",
            groupId = "atlas-waypoint-stream-alertas-${random.uuid}",
            properties = "auto.offset.reset=latest")
    public Mono<Void> alerta(ConsumerRecord<String, String> registro) {
        return Mono.justOrEmpty(
                        leer(registro, VERSIONES_ALERTA, CAMPOS_ALERTA)
                                .filter(datos -> esNuevo(registro)))
                .flatMap(datos -> empuje.alerta(vehiculoDe(datos), datos));
    }

    @KafkaListener(
            topics = "${waypoint.outbox.topic-entregas}",
            groupId = "atlas-waypoint-stream-entregas-${random.uuid}",
            properties = "auto.offset.reset=latest")
    public Mono<Void> entrega(ConsumerRecord<String, String> registro) {
        return Mono.justOrEmpty(
                        leer(registro, VERSIONES_ENTREGA, CAMPOS_ENTREGA)
                                .filter(datos -> esNuevo(registro)))
                .flatMap(datos -> empuje.entrega(vehiculoDe(datos), datos));
    }

    private static UUID vehiculoDe(Map<String, Object> datos) {
        return UUID.fromString(String.valueOf(datos.get("vehicleId")));
    }

    /**
     * Los campos del contrato, en orden, con {@code schemaVersion: 1} al frente; vacío si el
     * mensaje no sirve.
     */
    Optional<Map<String, Object>> leer(
            ConsumerRecord<String, String> registro, Set<Integer> versiones, List<String> campos) {
        Map<String, Object> mensaje;
        try {
            mensaje = json.readValue(registro.value(), MAPA);
        } catch (JacksonException e) {
            LOG.warn("{}: JSON inválido, se descarta", registro.topic(), e);
            return Optional.empty();
        }
        if (!(mensaje.get("schemaVersion") instanceof Integer version)
                || !versiones.contains(version)) {
            LOG.warn(
                    "{}: versión de esquema no soportada: {}",
                    registro.topic(),
                    mensaje.get("schemaVersion"));
            return Optional.empty();
        }
        if (mensaje.get("vehicleId") == null) {
            // El stream es por vehículo: un evento sin vehículo no tiene a quién llegar.
            return Optional.empty();
        }
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("schemaVersion", VERSION_SSE);
        for (String campo : campos) {
            datos.put(campo, mensaje.get(campo));
        }
        return Optional.of(datos);
    }

    private boolean esNuevo(ConsumerRecord<String, String> registro) {
        @Nullable Header cabecera = registro.headers().lastHeader(CABECERA_EVENT_ID);
        if (cabecera == null) {
            return true;
        }
        return vistos.primeraVez(new String(cabecera.value(), StandardCharsets.UTF_8));
    }
}
