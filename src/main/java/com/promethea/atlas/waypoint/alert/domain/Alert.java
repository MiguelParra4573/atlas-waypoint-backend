package com.promethea.atlas.waypoint.alert.domain;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Alerta operativa.
 *
 * <p>No puede haber dos abiertas del mismo vehículo, tipo y regla: lo impide el índice único
 * parcial {@code uk_alert_abierta_por_vehiculo_tipo_regla}, así que la deduplicación es del esquema
 * y no depende de que el motor de reglas se acuerde de comprobarla. Solo {@code ZONE_ENTRY} y
 * {@code OFF_HOURS} llevan regla; en los demás tipos es nula y queda una abierta por vehículo y
 * tipo.
 *
 * @param lastSeenAt se actualiza en cada repetición del episodio
 * @param acknowledgedBy id de {@code app_user}; sin clave foránea hasta la Fase 2
 * @param ruleId la regla propia de una alerta {@code ZONE_ENTRY} u {@code OFF_HOURS}; sin clave
 *     foránea, para que borrar la regla no toque el historial
 * @param ruleName el nombre que tenía la regla propia que la causó; nulo si fue una de fábrica
 * @param motivo por qué y dónde se abrió; vacío en las alertas anteriores a guardarlo
 */
@Table("alert")
public record Alert(
        @Id @Nullable UUID id,
        UUID vehicleId,
        @Nullable UUID deliveryId,
        AlertType type,
        AlertSeverity severity,
        AlertStatus status,
        @CreatedDate @Nullable OffsetDateTime triggeredAt,
        @LastModifiedDate @Nullable OffsetDateTime lastSeenAt,
        @Nullable UUID acknowledgedBy,
        @Nullable OffsetDateTime acknowledgedAt,
        @Nullable OffsetDateTime resolvedAt,
        @Nullable UUID ruleId,
        @Nullable String ruleName,
        @Embedded(onEmpty = Embedded.OnEmpty.USE_EMPTY) MotivoDeAlerta motivo) {

    public static Alert nueva(UUID vehicleId, AlertType type, AlertSeverity severity) {
        return activa(vehicleId, null, type, severity, null, null);
    }

    public static Alert deEntrega(UUID vehicleId, UUID deliveryId, AlertSeverity severity) {
        return activa(vehicleId, deliveryId, AlertType.DELIVERY_DELAYED, severity, null, null);
    }

    /** La de una regla propia de {@code ZONE_ENTRY} u {@code OFF_HOURS}. */
    public static Alert deRegla(
            UUID vehicleId, AlertType type, AlertSeverity severity, UUID ruleId, String ruleName) {
        return activa(vehicleId, null, type, severity, ruleId, ruleName);
    }

    private static Alert activa(
            UUID vehicleId,
            @Nullable UUID deliveryId,
            AlertType type,
            AlertSeverity severity,
            @Nullable UUID ruleId,
            @Nullable String ruleName) {
        return new Alert(
                null,
                vehicleId,
                deliveryId,
                type,
                severity,
                AlertStatus.ACTIVE,
                null,
                null,
                null,
                null,
                null,
                ruleId,
                ruleName,
                MotivoDeAlerta.vacio());
    }

    public Alert conMotivo(MotivoDeAlerta nuevo) {
        return new Alert(
                id,
                vehicleId,
                deliveryId,
                type,
                severity,
                status,
                triggeredAt,
                lastSeenAt,
                acknowledgedBy,
                acknowledgedAt,
                resolvedAt,
                ruleId,
                ruleName,
                nuevo);
    }

    /** La misma, con el nombre de la regla propia que la causó; no cambia la deduplicación. */
    public Alert conNombreDeRegla(@Nullable String nombre) {
        return new Alert(
                id,
                vehicleId,
                deliveryId,
                type,
                severity,
                status,
                triggeredAt,
                lastSeenAt,
                acknowledgedBy,
                acknowledgedAt,
                resolvedAt,
                ruleId,
                nombre,
                motivo);
    }

    /** Reconocimiento humano: no resuelve la alerta, solo deja constancia de quién la vio. */
    public Alert reconocida(UUID usuario, OffsetDateTime momento) {
        return new Alert(
                id,
                vehicleId,
                deliveryId,
                type,
                severity,
                AlertStatus.ACKNOWLEDGED,
                triggeredAt,
                lastSeenAt,
                usuario,
                momento,
                resolvedAt,
                ruleId,
                ruleName,
                motivo);
    }

    /** Cierre automático al cesar la condición; libera la deduplicación. */
    public Alert resuelta(OffsetDateTime momento) {
        return new Alert(
                id,
                vehicleId,
                deliveryId,
                type,
                severity,
                AlertStatus.RESOLVED,
                triggeredAt,
                lastSeenAt,
                acknowledgedBy,
                acknowledgedAt,
                momento,
                ruleId,
                ruleName,
                motivo);
    }
}
