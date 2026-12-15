package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import org.springframework.stereotype.Component;

/*
ESQUELETO · GeocercasVigentesAdapter
Qué es     Adaptador de GeocercasVigentesStore: una consulta con las asignadas y las globales.
Declara    `@Component public class GeocercasVigentesAdapter implements GeocercasVigentesStore`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 vigentesPara.
Terminaste ZonasDeVehiculosTests.unaGeocercaGlobalCubreAUnVehiculoSinFilas pasa. Al terminar,
           borra este comentario.
*/
@Component
public class GeocercasVigentesAdapter {

    /*
    1 · Campos y constructor
    Campos    private final R2dbcEntityTemplate template;  lo crea Spring Boot
    */

    /*
    2 · vigentesPara
    Firma     @Override public Flux<Geofence> vigentesPara(UUID vehicleId)
    Hace      SELECT g.* FROM geofence g WHERE g.active AND (g.fleet_wide OR EXISTS (SELECT 1
              FROM vehicle_geofence vg WHERE vg.geofence_id = g.id AND vg.vehicle_id = :vehiculo)),
              y cada fila convertida a Geofence.
    Ejemplo   SQL propio con filas convertidas a la entidad, con libros:
              return template.getDatabaseClient()
                      .sql("SELECT * FROM book WHERE author_id = :autor")
                      .bind("autor", autorId)
                      .map((fila, meta) -> template.getConverter().read(Book.class, fila, meta))
                      .all();
    Por qué   No se agrega a GeofenceRepository, que es tuyo de P03.
    */
}
