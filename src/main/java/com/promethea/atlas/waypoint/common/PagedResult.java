package com.promethea.atlas.waypoint.common;

/*
CLASE       PagedResult (record genérico, common)
PARA QUÉ    Una página de resultados del caso de uso con el total, sin depender de Spring Data.
SE USA EN   VehicleService.listar lo devuelve; VehiclePageResponse lo convierte en JSON.
ETAPA       Consultar

PASOS EN ORDEN
  1. Declararlo genérico, PagedResult<T>, con los componentes List<T> items, int page, int size y
     long total.
  2. En el constructor compacto, copiar la lista con List.copyOf para que nadie la modifique
     después.

LISTO CUANDO
  VehicleService.listar devuelve un PagedResult cuyo total coincide con countOperativos y cuyo
  size es el ya recortado por PageParams.

PARA ENTENDER
  Patrón    Objeto de valor genérico, reutilizable por cualquier listado de maestros.
  Hilos     No aplica: es un valor inmutable; se arma dentro de Mono.zip.
  Funciones BiFunction, de forma implícita: Mono.zip(items, total, (lista, n) -> new
            PagedResult<>(...)) combina dos resultados en uno.
  Evita     Devolver Page de Spring Data desde application: ataría el caso de uso a la librería.
*/
public record PagedResult() {}
