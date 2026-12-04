package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

/*
CLASE       VehicleInUseException (excepción, domain)
PARA QUÉ    Dice que el vehículo tiene entregas en tránsito y por eso no se puede sacar de operación.
SE USA EN   VehicleService, antes de retirar el vehículo o de pasarlo de ACTIVE a MAINTENANCE.

QUIÉN LA LANZA
  VehicleService, cuando el puerto OngoingDeliveries responde que el vehículo tiene al menos una
  entrega IN_TRANSIT.

CUÁNDO
  En la etapa Desactivar, y en Cambiar estado cuando el origen es ACTIVE y el destino MAINTENANCE.

CÓMO SE MUESTRA
  409 con un ProblemDetail que pide reasignar las entregas primero. La traduce
  ProblemDetailsHandler a través de ConflictException de common.

PASOS EN ORDEN
  1. Hacer que extienda ConflictException, del paquete common.
  2. Recibir el id del vehículo en el constructor y armar un mensaje que diga qué hacer:
     reasignar las entregas en tránsito antes de reintentar.

LISTO CUANDO
  Retirar un vehículo con una entrega IN_TRANSIT responde 409 y el vehículo sigue en su estado
  anterior, sin que ninguna entrega cambie.

PARA ENTENDER
  Patrón    Traducción de excepciones. Es 409 y no 422 porque los datos son válidos: lo que choca
            es el estado actual de otro recurso, la entrega.
  Hilos     No aplica: es un valor.
  Funciones Predicate: filter(enTransito -> !enTransito) deja seguir el flujo solo si no hay
            entregas en tránsito.
  Evita     Reasignar o cancelar entregas desde aquí: esta ficha solo rechaza el cambio.
*/
public class VehicleInUseException extends ConflictException {

    public VehicleInUseException(String vehicleId) {
        super(
                "El vehículo "
                        + vehicleId
                        + " tiene entregas en tránsito. Reasignarlas antes de reintentar.");
    }
}
