package com.promethea.atlas.waypoint.fleet.domain;

/*
CLASE       VehicleStatus (enum, domain) — lo que falta para la ficha P01
PARA QUÉ    Dice qué transiciones de la máquina de estados del vehículo están permitidas.
SE USA EN   Vehicle.cambiarEstado, y VehicleService para saber si un cambio pide revisar entregas.

Lo que ya está y no se toca: los cuatro valores y puedeRecibirEntregas.

VALORES
  IDLE, ACTIVE, MAINTENANCE, DECOMMISSIONED (ya declarados, con su restricción ck_vehicle_status).

REGLAS
  1. Escribir puedePasarA(VehicleStatus destino), que devuelve verdadero solo para estas siete:
     IDLE a ACTIVE, ACTIVE a IDLE, IDLE a MAINTENANCE, ACTIVE a MAINTENANCE, MAINTENANCE a IDLE,
     IDLE a DECOMMISSIONED y MAINTENANCE a DECOMMISSIONED.
  2. Hacer que desde DECOMMISSIONED devuelva falso para cualquier destino: es el estado final.
  3. Escribir terminal(), verdadero solo para DECOMMISSIONED.
  4. Escribir exigeSinEntregasEnTransito(VehicleStatus destino): verdadero cuando el cambio saca de
     operación a un vehículo que puede tener entregas en curso, es decir ACTIVE a MAINTENANCE y
     cualquier paso a DECOMMISSIONED. VehicleService lo usa para decidir si consulta las entregas.

LISTO CUANDO
  Una prueba parametrizada recorre los dieciséis pares de origen y destino y solo siete dan
  verdadero en puedePasarA.

PARA ENTENDER
  Patrón    Máquina de estados dentro del enum: cada valor sabe a dónde puede ir, sin tabla aparte.
  Hilos     No aplica: es un enum inmutable.
  Funciones No aplica: un switch con pattern matching sobre el enum, disponible en Java 21, se lee
            mejor que un mapa de Predicate.
  Evita     Escribir IDLE o ACTIVE desde la ficha P01: esas dos transiciones las produce la ficha
            P06 al mover la entrega (decisión G-WPT-016). Aquí solo se permiten, no se disparan.
*/
/**
 * Disponibilidad operativa del vehículo. No describe su conectividad: la falta de señal es una
 * alerta ({@code NO_SIGNAL}), no un estado.
 *
 * <p>Transiciones permitidas: IDLE &lt;-&gt; ACTIVE, IDLE &lt;-&gt; MAINTENANCE, ACTIVE -&gt;
 * MAINTENANCE, y desde IDLE o MAINTENANCE a DECOMMISSIONED, que es final.
 */
public enum VehicleStatus {

    /** Operativo y sin entrega en curso. */
    IDLE,

    /** Operativo y con al menos una entrega en curso. */
    ACTIVE,

    /** Fuera de servicio temporalmente; no se le pueden asignar entregas. */
    MAINTENANCE,

    /** Retirado. La fila se conserva porque la telemetría y las alertas la referencian. */
    DECOMMISSIONED;

    public boolean puedeRecibirEntregas() {
        return this == IDLE || this == ACTIVE;
    }
}
