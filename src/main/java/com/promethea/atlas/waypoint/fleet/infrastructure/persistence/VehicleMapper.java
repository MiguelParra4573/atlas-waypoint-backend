package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.AuditInfo;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import java.util.Objects;

/*
CLASE       VehicleMapper (implementación, traductor de persistencia, infrastructure)
PARA QUÉ    Convierte entre el vehículo del dominio y la fila de la tabla vehicle.
SE USA EN   VehicleStoreAdapter, en cada lectura y escritura.

MÉTODO POR MÉTODO
  aDominio(VehicleRow fila)
    1. Armar un AuditInfo con createdAt, createdBy, updatedAt y updatedBy de la fila.
    2. Llamar a Vehicle.reconstituir con el id, la placa, el tipo, la capacidad, el estado y ese
       AuditInfo. El id de una fila leída nunca es nulo.

  aFila(Vehicle vehiculo)
    1. Crear un VehicleRow con el id, la placa, el tipo, la capacidad y el estado del vehículo.
    2. Copiar los cuatro valores de vehiculo.auditoria() a sus columnas. Si se pierden, el UPDATE
       escribe null en created_at, que no lo admite.

  Forma de la clase
    1. Declararla final, con constructor privado y los dos métodos estáticos: no tiene estado ni
       dependencias, así que no hace falta que sea un bean.

LISTO CUANDO
  Guardar un vehículo, editarlo y volver a leerlo conserva created_at, y VehicleRepositoryTests
  sigue en verde.

PARA ENTENDER
  Patrón    Traductor entre modelos: es el precio de separar el dominio de la tabla, y compra un
            dominio sin anotaciones de base de datos.
  Hilos     No aplica: funciones puras y síncronas.
  Funciones Function: VehicleMapper::aDominio se pasa a map tal cual, en Mono y en Flux.
  Evita     Reglas de negocio aquí: solo copia campos. Evita también usar una librería de mapeo
            por reflexión para seis campos.
*/
public final class VehicleMapper {

    private VehicleMapper() {}

    public static Vehicle aDominio(VehicleRow vehicleRow) {
        AuditInfo auditInfo =
                new AuditInfo(
                        vehicleRow.createdAt(),
                        vehicleRow.createdBy(),
                        vehicleRow.updatedAt(),
                        vehicleRow.updatedBy());

        return Vehicle.reconstituir(
                Objects.requireNonNull(vehicleRow.id(), "Una fila leída siempre tiene id"),
                vehicleRow.plate(),
                vehicleRow.type(),
                vehicleRow.capacityKg(),
                vehicleRow.status(),
                auditInfo);
    }

    public static VehicleRow aFila(Vehicle vehiculo) {
        AuditInfo auditInfo = vehiculo.auditoria();

        return new VehicleRow(
                vehiculo.id(),
                vehiculo.plate(),
                vehiculo.type(),
                vehiculo.capacityKg(),
                vehiculo.status(),
                auditInfo.createdAt(),
                auditInfo.createdBy(),
                auditInfo.updatedBy(),
                auditInfo.updatedAt());
    }
}
