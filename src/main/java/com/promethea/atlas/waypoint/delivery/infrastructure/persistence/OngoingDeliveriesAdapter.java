package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import com.promethea.atlas.waypoint.fleet.application.OngoingDeliveries;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public class OngoingDeliveriesAdapter implements OngoingDeliveries {

    private final DeliveryRepository deliveryRepository;

    public OngoingDeliveriesAdapter(DeliveryRepository deliveryRepository) {
        this.deliveryRepository = deliveryRepository;
    }

    /** Cuenta también los paquetes: un vehículo en plena jornada no puede salir de servicio. */
    @Override
    public Mono<Boolean> tieneEntregasEnTransito(UUID vehicleId) {
        return deliveryRepository
                .findByVehicleId(vehicleId)
                .any(entrega -> entrega.status() == DeliveryStatus.IN_TRANSIT);
    }
}
