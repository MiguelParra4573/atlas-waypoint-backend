package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

/*
CLASE       VehiclePageResponse (DTO de salida, infrastructure/rest)
PARA QUÉ    Una página del listado de flota operativa con su total.
SE USA EN   VehicleController.listar.
ETAPA       Consultar

CAMPOS
  items  List<VehicleResponse>, ordenada por placa
  page   int, la página que se devolvió
  size   int, el tamaño aplicado después del tope de 200, no el pedido
  total  long, cuántos vehículos operativos hay en total

PASOS EN ORDEN
  1. Declarar los campos de arriba como componentes del record.
  2. Escribir la fábrica estática desde(PagedResult<Vehicle> resultado), que convierte cada
     elemento con VehicleResponse.desde.

LISTO CUANDO
  Un GET con size=500 responde a lo sumo 200 elementos y el campo size dice 200.

PARA ENTENDER
  Patrón    Objeto de transferencia; devolver el size aplicado le dice al cliente que se recortó.
  Hilos     No aplica: es un valor inmutable.
  Funciones Function en items().stream().map(VehicleResponse::desde).toList().
  Evita     Devolver Page de Spring Data: ata el contrato HTTP a la librería.
*/
public record VehiclePageResponse() {}
