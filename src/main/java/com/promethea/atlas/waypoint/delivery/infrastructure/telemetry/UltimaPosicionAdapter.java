package com.promethea.atlas.waypoint.delivery.infrastructure.telemetry;

import org.springframework.stereotype.Component;

/*
ESQUELETO · UltimaPosicionAdapter
Qué es     Adaptador de UltimaPosicion: lee la posición más reciente de la tabla position.
Declara    `@Component public class UltimaPosicionAdapter implements UltimaPosicion`
Orden      Dentro del cuerpo: 1 campo y constructor, 2 de.
Terminaste UltimaPosicionAdapterTests pasa entera. Al terminar, borra este comentario.
Por qué    SQL directo y no PositionRepository: ese repositorio es de telemetry, y ArchUnit no deja
           que delivery lo importe. Cuando la última posición viva en Redis (G-WPT-009, Fase 4),
           solo cambia este adaptador.
*/
@Component
public class UltimaPosicionAdapter {

    /*
    1 · Campo y constructor
    Campos    private final DatabaseClient db;  de org.springframework.r2dbc.core
    */

    /*
    2 · de
    Firma     @Override public Mono<PosicionDeVehiculo> de(UUID vehicleId)
    Hace      1. La consulta:
                 SELECT ts, lat, lon FROM position WHERE vehicle_id = :vehicleId
                 ORDER BY ts DESC LIMIT 1
              2. Convierte la fila en un PosicionDeVehiculo con vehicleId.
    Ejemplo   Una fila a un record, con otra tabla:
              return db.sql("SELECT name, price FROM product WHERE id = :id")
                      .bind("id", id)
                      .map(fila -> new Precio(fila.get("name", String.class),
                              fila.get("price", BigDecimal.class)))
                      .one();
    Ojo       fila.get devuelve @Nullable: envuelve con Objects.requireNonNull, o NullAway rompe
              el build. lat y lon son numeric: pídelas como Double.class.
    */
}
