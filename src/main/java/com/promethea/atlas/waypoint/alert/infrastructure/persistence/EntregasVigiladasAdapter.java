package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import org.springframework.stereotype.Component;

/*
ESQUELETO · EntregasVigiladasAdapter
Qué es     Adaptador de EntregasVigiladas: dos consultas sobre delivery y location.
Declara    `@Component public class EntregasVigiladasAdapter implements EntregasVigiladas`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 activaDe, 3 puntosActivos.
Terminaste EntregasVigiladasAdapterTests pasa entera. Al terminar, borra este comentario.
Por qué    SQL directo y no las clases de delivery: alert no puede importar su dominio
           (ArquitecturaTests), y solo hacen falta cuatro columnas. Igual que FlotaConocidaAdapter.
*/
@Component
public class EntregasVigiladasAdapter {

    /*
    1 · Campos y constructor
    Campos    private final DatabaseClient db;
    */

    /*
    2 · activaDe
    Firma     @Override public Mono<EntregaVigilada> activaDe(UUID vehicleId)
    Hace      1. SELECT id, planned_end, status FROM delivery WHERE vehicle_id = :vehiculo AND
                 status IN ('IN_TRANSIT', 'DELAYED') ORDER BY planned_end LIMIT 1.
              2. Con la fila: new EntregaVigilada(id, planned_end, "DELIVERED".equals(status)).
    Pista     fila.get("planned_end", OffsetDateTime.class); .one() para una sola fila.
    */

    /*
    3 · puntosActivos
    Firma     @Override public Flux<PuntoDeEntrega> puntosActivos()
    Hace      SELECT lat, lon, radius_m FROM location WHERE active, y cada fila a
              new PuntoDeEntrega(new PuntoGeo(lat, lon), radius_m).
    Pista     lat y lon son numeric: léelos como BigDecimal y usa doubleValue().
    */
}
