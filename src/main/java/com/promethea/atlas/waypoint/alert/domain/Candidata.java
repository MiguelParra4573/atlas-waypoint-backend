package com.promethea.atlas.waypoint.alert.domain;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Lo que una regla encontró: todavía no es una alerta, porque puede ser la repetición de una
 * abierta. Solo {@code DELIVERY_DELAYED} lleva {@code deliveryId}.
 */
public record Candidata(
        UUID vehicleId, AlertType type, @Nullable UUID deliveryId, MotivoDeAlerta motivo) {

    public static Candidata de(UUID vehicleId, AlertType type) {
        return new Candidata(vehicleId, type, null, MotivoDeAlerta.vacio());
    }

    public static Candidata deEntrega(UUID vehicleId, UUID deliveryId) {
        return new Candidata(
                vehicleId, AlertType.DELIVERY_DELAYED, deliveryId, MotivoDeAlerta.vacio());
    }

    public Candidata conMotivo(MotivoDeAlerta nuevo) {
        return new Candidata(vehicleId, type, deliveryId, nuevo);
    }
}
