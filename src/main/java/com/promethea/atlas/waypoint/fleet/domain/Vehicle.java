package com.promethea.atlas.waypoint.fleet.domain;

/*
CLASE       Vehicle (entidad, raíz de agregado, domain)
PARA QUÉ    El vehículo de la flota con sus reglas: la placa no cambia y el estado sigue su máquina.
SE USA EN   VehicleService lo crea y lo cambia; VehicleMapper lo convierte desde y hacia VehicleRow.
ETAPAS      Crear, Actualizar, Cambiar estado, Desactivar

Es una clase y no un record porque es una entidad: dos vehículos son el mismo si tienen el mismo
id, aunque cambien sus datos. Un record compara todos sus campos, y eso es lo correcto para un
objeto de valor como AuditInfo o PageParams, no para una entidad.

No lleva anotaciones de Spring Data: la tabla la describe VehicleRow, en infrastructure/persistence.

PASOS EN ORDEN
  1. Declarar la clase final con estos campos privados y finales: @Nullable UUID id, String plate,
     String type, @Nullable Integer capacityKg, VehicleStatus status y AuditInfo auditoria. Son
     seis, no nueve: las cuatro columnas de auditoría van agrupadas en AuditInfo.
  2. Escribir un constructor privado que reciba los seis y haga cumplir las invariantes: placa no
     vacía y de hasta 20 caracteres, tipo no vacío, capacidad nula o mayor o igual a cero. Si algo
     falla, lanza IllegalArgumentException: llegar aquí con datos malos es un error de programación,
     porque Bean Validation ya filtró la entrada.
  3. [Crear] Escribir la fábrica estática nuevo(String plate, String type, @Nullable Integer
     capacityKg): id nulo, estado IDLE y AuditInfo.vacia(). El id lo pone Postgres al insertar.
  4. Escribir la fábrica estática reconstituir, que recibe los seis campos del paso 1 en el mismo
     orden y con el id ya no nulo. Solo la usa VehicleMapper para rearmar un vehículo que ya existe
     en la base.
  5. [Actualizar] Escribir editar(String type, @Nullable Integer capacityKg): devuelve un vehículo
     nuevo con el tipo y la capacidad cambiados y todo lo demás igual. La placa no es parámetro:
     así la regla "la placa no se edita" la impone la firma.
  6. [Cambiar estado] Escribir cambiarEstado(VehicleStatus destino): pregunta a
     status.puedePasarA(destino); si responde que no, lanza InvalidVehicleTransitionException con
     el estado actual y el destino; si responde que sí, devuelve una copia con el estado nuevo.
  7. [Cambiar estado] Hacer que cambiarEstado devuelva el mismo objeto, sin error, cuando el
     destino es igual al estado actual: repetir la misma transición deja el mismo estado.
  8. [Desactivar] Escribir retirar(): delega en cambiarEstado(VehicleStatus.DECOMMISSIONED).
  9. Escribir los métodos de lectura (id, plate, type, capacityKg, status, auditoria), sin setters.
  10. Sobrescribir equals y hashCode comparando solo el id. Dos vehículos sin id todavía no son
      iguales entre sí, salvo que sean el mismo objeto.

LISTO CUANDO
  VehicleTests demuestra, sin Spring, que nuevo deja el estado en IDLE, que editar conserva la
  placa y el id, que cambiarEstado rechaza DECOMMISSIONED hacia IDLE y ACTIVE hacia
  DECOMMISSIONED, que repetir una transición no falla y que dos vehículos con el mismo id son
  iguales aunque tengan distinto tipo.

PARA ENTENDER
  Patrón    Raíz de agregado inmutable: cada cambio devuelve un objeto nuevo y el constructor
            garantiza que ninguno nace inválido. Las dos fábricas separan "es nuevo" de "ya
            existía", y eso evita un constructor público de seis parámetros.
  Hilos     No aplica: es inmutable y sus métodos son funciones puras y síncronas. Al ser
            inmutable se puede pasar entre operadores de Reactor sin cuidado extra.
  Funciones UnaryOperator: editar y cambiarEstado son cambios que devuelven el mismo tipo, pero
            tienen nombre de negocio, así que van como métodos y no como lambdas sueltas.
  Evita     Setters, anotaciones de Spring y leer la hora del sistema (una regla de ArchUnit lo
            prohíbe en domain): las fechas de auditoría las pone la base.
*/
public class Vehicle {}
