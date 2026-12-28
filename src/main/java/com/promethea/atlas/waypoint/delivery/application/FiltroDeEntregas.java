package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Filtros del listado de entregas; nulo no filtra y los que vienen se cumplen todos a la vez.
 *
 * <p>Fechas: la ventana comprometida {@code [plannedStart, plannedEnd)} tiene que solaparse con
 * {@code [desde, hasta)}, es decir {@code plannedStart < hasta} y {@code plannedEnd > desde}. Una
 * ventana que solo toca un extremo no entra.
 *
 * @param originCenterId las entregas que salen de un punto con el mismo nombre y coordenadas que el
 *     centro, que es como se guarda ese origen
 * @param sinAsignar verdadero, sin vehículo; falso, con vehículo
 * @param texto trozo del nombre del origen o del destino, o de la placa del vehículo
 * @param ascendente por inicio de la ventana: de la más antigua a la más reciente
 */
public record FiltroDeEntregas(
        @Nullable DeliveryStatus estado,
        @Nullable UUID vehicleId,
        @Nullable UUID originLocationId,
        @Nullable UUID originCenterId,
        @Nullable UUID destinationLocationId,
        @Nullable Boolean sinAsignar,
        @Nullable OffsetDateTime desde,
        @Nullable OffsetDateTime hasta,
        @Nullable String texto,
        boolean ascendente) {

    public static FiltroDeEntregas ninguno() {
        return new FiltroDeEntregas(null, null, null, null, null, null, null, null, null, false);
    }
}
