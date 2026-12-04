package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/*
CLASE       VehicleUpdateRequest (DTO de entrada, infrastructure/rest)
PARA QUÉ    Cuerpo del PUT /vehicles/{id}: los datos que se pueden editar de un vehículo.
SE USA EN   VehicleController.editar.
ETAPA       Actualizar

CAMPOS Y VALIDACIONES
  type        String, @NotBlank y @Size(max = 30): la columna vehicle.type es varchar(30).
  capacityKg  Integer anotado @Nullable; si viene, @PositiveOrZero.

No lleva plate: la placa no se edita después del alta, y dejarla fuera del contrato hace
imposible pedirlo. Tampoco lleva status: el estado cambia por su propia ruta.

LISTO CUANDO
  Un PUT con un tipo nuevo responde 200, el vehículo conserva su placa y updated_at cambia.

PARA ENTENDER
  Patrón    Objeto de transferencia por operación: cada etapa recibe solo lo que puede cambiar.
  Hilos     No aplica: es un valor inmutable.
  Funciones No aplica.
  Evita     Aceptar plate y descartarlo en silencio: el cliente creería que se editó.
*/
public record VehicleUpdateRequest(
        @NotBlank @Size(max = 30) String type, @Nullable @PositiveOrZero Integer capacityKg) {}
