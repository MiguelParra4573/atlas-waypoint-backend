package com.promethea.atlas.waypoint.telemetry.application;

import org.springframework.stereotype.Service;

/*
ESQUELETO · IngestaDeTelemetria
Qué es     Caso de uso de P09: decide qué pasa con una lectura ya leída del mensaje.
Lo usan    TelemetriaConsumer, una vez por mensaje.
Declara    `@Service public class IngestaDeTelemetria`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 ingerir.
Terminaste IngestaDeTelemetriaTests pasa entera. Al terminar, borra este comentario.
*/
@Service
public class IngestaDeTelemetria {

    /*
    1 · Campos y constructor
    Campos    FlotaConocida flota e HistorialDePosiciones historial, los dos `private final`.
    */

    /*
    2 · ingerir
    Firma     public Mono<ResultadoDeIngesta> ingerir(Position posicion)
    Devuelve  ACEPTADA o DUPLICADA. VehiculoDesconocidoException si el vehículo no existe; el
              error de la base, tal cual.
    Hace      1. Boolean existe: flota.existe(posicion.vehicleId()).
              2. Si no existe, Mono.error con VehiculoDesconocidoException.
              3. Boolean nueva: historial.guardar(posicion).
              4. ACEPTADA si nueva es true; DUPLICADA si es false.
    Operadores
      .filter(existe -> existe).switchIfEmpty(Mono.error(() -> new VehiculoDesconocidoException(id)))
          Deja pasar solo el true; el false queda vacío y el vacío se vuelve error.
      .flatMap(existe -> historial.guardar(posicion))
          Sigue con otra operación que también devuelve Mono.
    Sin decidir Las etapas 5, 6 y 7 van aquí, después del paso 3, en la Fase 4 y la 6:
              - última posición en Redis: escritura condicional por ts o a ciegas, G-WPT-019;
              - empuje al sink del SSE: nombre y contrato del evento, G-WPT-023;
              - entrega al motor de reglas de P14.
    */
}
