package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertStatus;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.common.validacion.Placas;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

/**
 * Las alertas abiertas agrupadas por vehículo (la bandeja de P15). Es un modelo de lectura: a cada
 * grupo le suma la placa, el estado y el conductor asignado, que son de fleet.
 */
public interface BandejaDeAlertas {

    /**
     * Una página de vehículos con alguna alerta que cumpla el filtro, sin los dados de baja:
     * primero la gravedad máxima, luego el disparo más reciente y luego el id del vehículo.
     */
    Mono<Contenido> consultar(Filtro filtro, PageParams pagina);

    /**
     * Se aplica a las alertas; nulo es no filtrar.
     *
     * @param placa un trozo de la placa, sin distinguir mayúsculas
     */
    record Filtro(
            @Nullable AlertType type,
            @Nullable AlertSeverity severity,
            @Nullable AlertStatus status,
            @Nullable String placa) {

        public Filtro {
            placa = placa == null || placa.isBlank() ? null : Placas.normalizar(placa);
        }
    }

    /**
     * Un vehículo y sus alertas filtradas.
     *
     * @param driverName el conductor asignado ahora
     * @param alertas nunca vacía; la más grave primero y luego la más reciente
     */
    record Vehiculo(
            UUID vehicleId,
            String plate,
            String vehicleStatus,
            @Nullable String driverName,
            List<Alert> alertas) {

        public Vehiculo {
            alertas = List.copyOf(alertas);
        }

        public AlertSeverity gravedadMaxima() {
            return alertas.stream()
                    .map(Alert::severity)
                    .max(Comparator.naturalOrder())
                    .orElseThrow();
        }

        public int sinReconocer() {
            return (int) alertas.stream().filter(a -> a.status() == AlertStatus.ACTIVE).count();
        }

        public OffsetDateTime ultimoDisparo() {
            return alertas.stream()
                    .map(a -> Objects.requireNonNull(a.triggeredAt()))
                    .max(Comparator.naturalOrder())
                    .orElseThrow();
        }
    }

    /**
     * La página y los totales de alertas de toda la consulta filtrada, no solo de la página. El
     * total de la página cuenta vehículos.
     */
    record Contenido(
            PagedResult<Vehiculo> vehiculos, long alertasAbiertas, long alertasSinReconocer) {}
}
