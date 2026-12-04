package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import jakarta.validation.constraints.NotNull;

/*
CLASE       VehicleStatusRequest (DTO de entrada, infrastructure/rest)
PARA QUÉ    Cuerpo del PATCH /vehicles/{id}/status: el estado al que se quiere llevar el vehículo.
SE USA EN   VehicleController.cambiarEstado.
ETAPA       Cambiar estado

CAMPOS Y VALIDACIONES
  status  VehicleStatus, @NotNull. Jackson rechaza un texto que no sea uno de los cuatro valores.
          Que el destino sea MAINTENANCE o IDLE lo decide VehicleService, no la validación: así
          el rechazo sale con el estado de origen en el mensaje.

LISTO CUANDO
  Un PATCH con status MAINTENANCE sobre un vehículo IDLE responde 200 con el estado nuevo, y uno
  con status DECOMMISSIONED responde 422 y remite a la ruta de retiro.

PARA ENTENDER
  Patrón    Objeto de transferencia; usar el enum del dominio como tipo de campo es aceptable
            porque es un vocabulario cerrado y estable.
  Hilos     No aplica: es un valor inmutable.
  Funciones No aplica.
  Evita     Recibir el estado como String y convertirlo a mano.
*/
public record VehicleStatusRequest(@NotNull VehicleStatusDto status) {}
