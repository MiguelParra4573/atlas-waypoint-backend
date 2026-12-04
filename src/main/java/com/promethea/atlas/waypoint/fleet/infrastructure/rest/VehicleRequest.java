package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/*
CLASE       VehicleRequest (DTO de entrada, infrastructure/rest)
PARA QUÉ    Cuerpo del POST /vehicles: los datos mínimos para dar de alta un vehículo.
SE USA EN   VehicleController.crear.
ETAPA       Crear

CAMPOS Y VALIDACIONES
  plate       String, @NotBlank y @Size(max = 20): la columna vehicle.plate es varchar(20).
  type        String, @NotBlank y @Size(max = 30): la columna vehicle.type es varchar(30).
  capacityKg  Integer anotado @Nullable, opcional; si viene, @PositiveOrZero.

No lleva status: el vehículo nace en IDLE sin que el cliente lo pida. Tampoco lleva id ni fechas:
los pone la base y la auditoría.

LISTO CUANDO
  Un POST con plate vacío, type nulo o capacityKg negativo responde 422 y el ProblemDetail nombra
  cada campo inválido.

PARA ENTENDER
  Patrón    Objeto de transferencia separado de la entidad: el contrato HTTP no cambia porque
            cambie una columna.
  Hilos     No aplica: es un valor inmutable.
  Funciones No aplica.
  Evita     Reutilizar Vehicle como cuerpo de la petición.
*/
public record VehicleRequest(
        @NotBlank @Size(max = 20) String plate,
        @NotBlank @Size(max = 30) String type,
        @Nullable @PositiveOrZero Integer capacityKg) {}
