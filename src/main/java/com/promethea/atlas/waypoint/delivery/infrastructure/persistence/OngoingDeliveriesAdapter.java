package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

/*
CLASE       OngoingDeliveriesAdapter (implementación, adaptador de persistencia, infrastructure)
PARA QUÉ    Responde a fleet si un vehículo tiene entregas en tránsito, leyendo la tabla delivery.
SE USA EN   Spring lo inyecta en fleet.application.VehicleService a través del puerto
            OngoingDeliveries.
ETAPAS      Cambiar estado, Desactivar

MÉTODO POR MÉTODO
  constructor
    1. Anotar con @Component, declarar implements OngoingDeliveries (de fleet.application) y
       recibir DeliveryRepository por constructor.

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
public class OngoingDeliveriesAdapter {}
