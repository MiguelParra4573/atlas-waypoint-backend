package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import org.springframework.stereotype.Component;

/*
ESQUELETO · FlotaConocidaAdapter
Qué es     Adaptador de FlotaConocida: consulta si el vehicleId está en la tabla vehicle.
Declara    `@Component public class FlotaConocidaAdapter implements FlotaConocida`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 existe.
Terminaste FlotaConocidaAdapterTests pasa entera. Al terminar, borra este comentario.
Por qué    SQL directo sobre vehicle y no la clase de fleet: telemetry no puede importar nada de
           fleet fuera de su application (ArquitecturaTests), y solo hace falta el id.
*/
@Component
public class FlotaConocidaAdapter {

    /*
    1 · Campos y constructor
    Campos    private final DatabaseClient db;
    */

    /*
    2 · existe
    Firma     @Override public Mono<Boolean> existe(UUID vehicleId)
    Hace      SELECT EXISTS (SELECT 1 FROM vehicle WHERE id = :id), con :id = vehicleId, y lee la
              única columna como Boolean.
    Ejemplo   Una consulta con un parámetro y una sola columna, sobre libros:
              return db.sql("SELECT count(*) FROM book WHERE author_id = :autor")
                      .bind("autor", autorId)
                      .map(fila -> fila.get(0, Long.class))
                      .one();
    */
}
