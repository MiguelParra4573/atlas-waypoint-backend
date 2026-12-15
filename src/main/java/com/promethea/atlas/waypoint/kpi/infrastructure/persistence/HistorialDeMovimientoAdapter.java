package com.promethea.atlas.waypoint.kpi.infrastructure.persistence;

import org.springframework.stereotype.Component;

/*
ESQUELETO · HistorialDeMovimientoAdapter
Qué es     Adaptador de HistorialDeMovimiento: las posiciones del rango, de toda la flota.
Declara    `@Component public class HistorialDeMovimientoAdapter implements HistorialDeMovimiento`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 muestras.
Terminaste HistorialDeMovimientoAdapterTests pasa entera. Al terminar, borra este comentario.
Igual a    EntregasCerradasAdapter, en este mismo paquete, para DatabaseClient.
*/
@Component
public class HistorialDeMovimientoAdapter {

    /*
    1 · Campos y constructor
    Campos    private final DatabaseClient db;
    */

    /*
    2 · muestras
    Firma     @Override public Flux<MuestraDePosicion> muestras(RangoDeKpis rango)
    Hace      1. La consulta:
                 SELECT vehicle_id, ts, lat, lon, speed_kmh FROM position
                 WHERE ts >= :desde AND ts < :hasta
                 ORDER BY vehicle_id, ts
              2. bind de desde y hasta.
              3. Cada fila a MuestraDePosicion: vehicle_id como UUID, ts como OffsetDateTime,
                 lat y lon como BigDecimal pasados a double, y speed_kmh como BigDecimal que
                 puede venir nulo.
              4. .all() en vez de .one(): son muchas filas.
    Pista     BigDecimal velocidad = fila.get("speed_kmh", BigDecimal.class);
              velocidad == null ? null : velocidad.doubleValue()
    Sin decidir G-WPT-043 y G-WPT-008: con un rango largo la consulta recorre todo lo acumulado en
              position, que no está particionada. No pongas un tope por tu cuenta.
    */
}
