package com.promethea.atlas.waypoint.fleet.application;

import java.util.UUID;
import reactor.core.publisher.Mono;

/*
CLASE       OngoingDeliveries (interface, puerto de salida, application)
PARA QUÉ    Pregunta si un vehículo tiene entregas en tránsito, sin que fleet conozca a delivery.
SE USA EN   VehicleService la usa; OngoingDeliveriesAdapter, en
            delivery/infrastructure/persistence, la implementa.
ETAPAS      Cambiar estado, Desactivar

FIRMAS A DECLARAR
  Mono<Boolean> tieneEntregasEnTransito(UUID vehicleId)

CONTRATO
  1. Devuelve verdadero si existe al menos una entrega del vehículo en estado IN_TRANSIT.
  2. Devuelve falso, nunca vacío, si el vehículo no tiene entregas o si ninguna está en tránsito.
  3. No modifica ninguna entrega.

LISTO CUANDO
  VehicleService decide el 409 llamando solo a este método, y fleet no importa ninguna clase de
  delivery: la regla de ArchUnit entre_modulos_solo_se_entra_por_application sigue en verde.

PARA ENTENDER
  Patrón    Inversión de dependencias entre módulos: fleet define lo que necesita y delivery lo
            implementa. La dependencia va de delivery hacia fleet.application, que es la única
            puerta permitida, y no se forma un ciclo entre módulos.
  Hilos     Ninguno propio: devuelve Mono.
  Funciones Predicate: con un solo método que responde sí o no podría ser una interfaz funcional,
            pero tiene nombre de negocio, así que se queda como interfaz propia.
  Evita     Hacer que fleet importe DeliveryRepository o DeliveryStatus.
*/
public interface OngoingDeliveries {

    Mono<Boolean> tieneEntregasEnTransito(UUID vehicleId);
}
