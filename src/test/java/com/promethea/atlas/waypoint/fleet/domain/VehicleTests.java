package com.promethea.atlas.waypoint.fleet.domain;

/*
CLASE       VehicleTests (prueba unitaria de dominio, sin Spring)
PARA QUÉ    Demuestra la máquina de estados del vehículo y que la placa no se edita.
SE USA EN   ./mvnw verify; corre en milisegundos porque no levanta contexto ni base.

PRUEBAS A ESCRIBIR, EN ORDEN
  1. soloSietePasesEstanPermitidos: prueba parametrizada con @MethodSource que recorre los
     dieciséis pares de VehicleStatus y comprueba que puedePasarA da verdadero solo en los siete
     de la ficha.
  2. unRetiradoNoVuelveAOperar: Vehicle en DECOMMISSIONED, cambiarEstado(IDLE) lanza
     InvalidVehicleTransitionException.
  3. unActivoNoSeRetiraDirecto: Vehicle en ACTIVE, retirar() lanza
     InvalidVehicleTransitionException.
  4. repetirLaMismaTransicionNoFalla: Vehicle en MAINTENANCE, cambiarEstado(MAINTENANCE) devuelve
     el mismo estado sin error.
  5. editarConservaLaPlaca: editar con otro tipo y capacidad devuelve la misma placa y el mismo id.
  6. exigeSinEntregasEnTransitoSoloAlSacarDeOperacion: verdadero para ACTIVE a MAINTENANCE y para
     cualquier destino DECOMMISSIONED; falso para IDLE a MAINTENANCE y MAINTENANCE a IDLE.
  7. unVehiculoNuevoNaceEnIdleSinId: Vehicle.nuevo deja el estado en IDLE y el id nulo.
  8. noSeConstruyeConDatosInvalidos: placa vacía, placa de 21 caracteres o capacidad negativa
     lanzan IllegalArgumentException.
  9. dosVehiculosConElMismoIdSonIguales: reconstituir dos con el mismo id y distinto tipo da
     equals verdadero y el mismo hashCode.

LISTO CUANDO
  Las nueve pruebas pasan y el reporte de JaCoCo muestra cubiertas todas las ramas de puedePasarA.

PARA ENTENDER
  Patrón    Prueba de reglas puras: el dominio no depende de nada, así que se prueba con JUnit
            directo, sin Spring ni Testcontainers.
  Hilos     No aplica: todo es síncrono.
  Funciones Supplier en assertThatThrownBy(() -> vehiculo.retirar()).
  Evita     Levantar @SpringBootTest para esto: cuesta segundos y no agrega nada.
*/
class VehicleTests {}
