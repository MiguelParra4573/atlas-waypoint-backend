package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import com.promethea.atlas.waypoint.fleet.application.OngoingDeliveries;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/*
CLASE       OngoingDeliveriesAdapter (implementación, adaptador de persistencia, infrastructure)
PARA QUÉ    Responde a fleet si un vehículo tiene entregas en tránsito, leyendo la tabla delivery.
SE USA EN   Spring lo inyecta en fleet.application.VehicleService a través del puerto
            OngoingDeliveries.
ETAPAS      Cambiar estado, Desactivar

MÉTODO POR MÉTODO
  clase
    1. Declarar `@Component public class OngoingDeliveriesAdapter implements OngoingDeliveries`,
       con OngoingDeliveries de fleet.application y @Component de org.springframework.stereotype.

  constructor
    1. Declarar el campo `private final DeliveryRepository deliveryRepository`.
    2. Escribir `public OngoingDeliveriesAdapter(DeliveryRepository deliveryRepository)` y asignar
       el campo.

  tieneEntregasEnTransito(UUID vehicleId)
    1. Pedir repository.findByVehicleId(vehicleId): la consulta usa el índice
       ix_delivery_vehicle_status.
    2. Responder con any(entrega -> entrega.status() == DeliveryStatus.IN_TRANSIT), que devuelve
       Mono<Boolean> y corta en cuanto encuentra la primera.
    3. Si más adelante el volumen lo pide, cambiarlo por una consulta exists en
       DeliveryRepository; el contrato del puerto no cambia.

LISTO CUANDO
  VehicleControllerTests demuestra que retirar un vehículo con una entrega IN_TRANSIT da 409, y la
  regla de ArchUnit entre_modulos_solo_se_entra_por_application sigue en verde.

PARA ENTENDER
  Patrón    Adaptador de otro módulo: delivery implementa lo que fleet pidió, así fleet no conoce
            a delivery.
  Hilos     Ninguno propio.
  Funciones Predicate en any: decide sí o no por cada entrega.
  Evita     Usar DeliveryStatus.enCurso(): también cuenta DELAYED, y la ficha P01 pide solo
            IN_TRANSIT. Evita también cambiar el estado de alguna entrega desde aquí.
*/
@Component
public class OngoingDeliveriesAdapter implements OngoingDeliveries {

    private final DeliveryRepository deliveryRepository;

    public OngoingDeliveriesAdapter(DeliveryRepository deliveryRepository) {
        this.deliveryRepository = deliveryRepository;
    }

    @Override
    public Mono<Boolean> tieneEntregasEnTransito(UUID vehicleId) {
        return deliveryRepository
                .findByVehicleId(vehicleId)
                .any(entrega -> entrega.status() == DeliveryStatus.IN_TRANSIT);
    }
}
