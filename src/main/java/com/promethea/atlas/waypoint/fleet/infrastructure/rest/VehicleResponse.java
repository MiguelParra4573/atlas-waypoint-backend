package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/*
CLASE       VehicleResponse (DTO de salida, infrastructure/rest)
PARA QUÉ    Lo que la API devuelve de un vehículo.
SE USA EN   Todas las respuestas de VehicleController y dentro de VehiclePageResponse.
ETAPAS      Crear, Actualizar, Cambiar estado, Desactivar, Consultar

CAMPOS
  id          UUID
  plate       String
  type        String
  capacityKg  Integer, puede ser nulo
  status      VehicleStatus
  createdAt   OffsetDateTime
  updatedAt   OffsetDateTime

PASOS EN ORDEN
  1. Declarar los campos de arriba como componentes del record.
  2. Escribir la fábrica estática desde(Vehicle vehiculo), que copia campo por campo.

No expone createdBy ni updatedBy: hoy se escriben nulos hasta que la Fase 2 traiga autenticación.

LISTO CUANDO
  El JSON de la respuesta del alta trae id, plate, type, capacityKg, status en IDLE y las dos
  fechas, y ningún campo más.

PARA ENTENDER
  Patrón    Objeto de transferencia con fábrica estática de conversión.
  Hilos     No aplica: es un valor inmutable.
  Funciones Function: VehicleResponse::desde se pasa a map tal cual.
  Evita     Una clase mapper aparte para un solo método.
*/
public record VehicleResponse(
        UUID id,
        String plate,
        String type,
        @Nullable Integer capacityKg,
        VehicleStatusDto status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {

    public static VehicleResponse desde(Vehicle vehicle) {
        return new VehicleResponse(
                vehicle.id(),
                vehicle.plate(),
                vehicle.type(),
                vehicle.capacityKg(),
                VehicleStatusDto.desde(vehicle.status()),
                vehicle.auditoria().createdAt(),
                vehicle.auditoria().updatedAt());
    }
}
