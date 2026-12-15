package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import org.springframework.stereotype.Component;

/*
ESQUELETO · LoteDePosiciones
Qué es     Adaptador de HistorialDePosiciones: junta posiciones y las escribe juntas en position
           (etapas 4 y 8 de P09).
Declara    `@Component public class LoteDePosiciones implements HistorialDePosiciones`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 guardar, 3 escribir.
Terminaste LoteDePosicionesTests pasa entera. Al terminar, borra este comentario.
Concepto   Lote. Escribir 500 filas en una sentencia cuesta casi lo mismo que escribir una. El
           precio: si el proceso muere, se pierde lo que esperaba en el lote; como el offset no se
           confirmó, Kafka lo vuelve a entregar.
*/
@Component
public class LoteDePosiciones {

    /*
    1 · Campos y constructor
    Campos    private final DatabaseClient db;
              private final Sinks.Many<Pendiente> entrada;  Sinks.many().unicast()
                  .onBackpressureBuffer(): la cola de posiciones que esperan su lote
              record Pendiente(Position posicion, Sinks.One<Boolean> respuesta) {}  anidado
    Hace      En el constructor, con TelemetriaProperties:
              entrada.asFlux().bufferTimeout(tamanoLote, ventanaLote)
                  .concatMap(this::escribir).subscribe();
    Concepto  bufferTimeout(500, 1 s) entrega una lista cuando junta 500 o cuando pasa 1 segundo,
              lo que ocurra primero. concatMap escribe los lotes de a uno, en orden.
    */

    /*
    2 · guardar
    Firma     @Override public Mono<Boolean> guardar(Position posicion)
    Hace      1. Sinks.One<Boolean> respuesta = Sinks.one().
              2. entrada.emitNext(new Pendiente(posicion, respuesta), Sinks.EmitFailureHandler
                 .busyLooping(Duration.ofSeconds(1))): varios hilos pueden emitir a la vez.
              3. Devuelve respuesta.asMono(): se completa cuando escribir termina su lote.
    */

    /*
    3 · escribir
    Firma     private Mono<Void> escribir(List<Pendiente> lote)
    Hace      1. Un solo INSERT INTO position (vehicle_id, ts, lat, lon, speed_kmh, heading_deg)
                 VALUES (...), (...) ... ON CONFLICT (vehicle_id, ts) DO NOTHING
                 RETURNING vehicle_id, ts.
              2. Set de las (vehicle_id, ts) devueltas: son las filas nuevas.
              3. A cada pendiente, respuesta.tryEmitValue(true) si su par está en el Set; false
                 si no: era un duplicado.
              4. Si el INSERT falla, respuesta.tryEmitError(error) a todos, y devuelve Mono.empty()
                 para que el flujo de lotes siga vivo.
    Pista     Arma los VALUES con un parámetro por celda (:v0, :t0, :a0...) y bind en un bucle.
    Ojo       Sin ON CONFLICT, un duplicado dentro del lote haría fallar el lote entero. El
              índice uk_position_vehicle_ts es la garantía; el Set solo informa cuál fue nuevo.
    */
}
