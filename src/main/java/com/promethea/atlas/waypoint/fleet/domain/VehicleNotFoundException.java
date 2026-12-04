package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

/*
CLASE       VehicleNotFoundException (excepción, domain)
PARA QUÉ    Dice que no existe un vehículo con el id pedido.
SE USA EN   VehicleService, al editar, cambiar de estado o retirar un vehículo.

QUIÉN LA LANZA
  VehicleService, cuando el puerto VehicleStore devuelve vacío al buscar por id.

CUÁNDO
  En las etapas Actualizar, Cambiar estado y Desactivar de la ficha P01, antes de tocar nada.

CÓMO SE MUESTRA
  404 con un ProblemDetail. La traduce ProblemDetailsHandler a través de la clase base
  NotFoundException de common; esta clase no sabe nada de HTTP.

PASOS EN ORDEN
  1. Hacer que extienda NotFoundException, del paquete common.
  2. Recibir el id del vehículo en el constructor y armar un mensaje que lo nombre.

LISTO CUANDO
  Un PUT a /vehicles con un id que no existe responde 404 con un cuerpo ProblemDetail que nombra
  ese id.

PARA ENTENDER
  Patrón    Traducción de excepciones: el dominio dice qué pasó y el borde HTTP decide el código.
  Hilos     No aplica: es un valor; se crea dentro del flujo reactivo con Mono.error.
  Funciones Supplier: Mono.error(() -> new VehicleNotFoundException(id)) la crea solo si hace falta.
  Evita     Importar HttpStatus o cualquier clase de Spring web: el dominio no conoce HTTP.
*/
public class VehicleNotFoundException extends NotFoundException {
    public VehicleNotFoundException(UUID id) {
        super("No existe un vehículo con el id " + id);
    }
}
