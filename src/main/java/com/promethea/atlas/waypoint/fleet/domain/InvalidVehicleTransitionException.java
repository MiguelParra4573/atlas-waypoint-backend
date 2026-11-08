package com.promethea.atlas.waypoint.fleet.domain;

/*
CLASE       InvalidVehicleTransitionException (excepción, domain)
PARA QUÉ    Dice que la máquina de estados del vehículo no permite pasar del estado actual al pedido.
SE USA EN   Vehicle, al cambiar de estado; la deja pasar VehicleService hasta el borde HTTP.

QUIÉN LA LANZA
  El método de Vehicle que cambia el estado, cuando VehicleStatus responde que la transición no
  está permitida. Ejemplos: de DECOMMISSIONED a IDLE, o de ACTIVE directo a DECOMMISSIONED.

CUÁNDO
  En las etapas Cambiar estado y Desactivar.

CÓMO SE MUESTRA
  422 con un ProblemDetail que nombra el estado de origen y el de destino. La traduce
  ProblemDetailsHandler a través de BusinessRuleException de common.

PASOS EN ORDEN
  1. Hacer que extienda BusinessRuleException, del paquete common.
  2. Recibir el estado de origen y el de destino en el constructor.
  3. Armar un mensaje que nombre los dos estados.

LISTO CUANDO
  Pedir el paso de un vehículo retirado a IDLE responde 422 y el vehículo sigue en DECOMMISSIONED.

PARA ENTENDER
  Patrón    Raíz de agregado: Vehicle protege su propia máquina de estados y lanza esta excepción.
  Hilos     No aplica: se lanza dentro de una función pura y síncrona del dominio.
  Funciones No aplica.
  Evita     Validar la transición en el controlador o en el servicio: la regla es del dominio.
*/
public class InvalidVehicleTransitionException {}
