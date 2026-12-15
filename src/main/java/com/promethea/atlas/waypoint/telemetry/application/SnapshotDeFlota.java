package com.promethea.atlas.waypoint.telemetry.application;

import org.springframework.stereotype.Service;

/*
ESQUELETO · SnapshotDeFlota
Qué es     Caso de uso de P10: la foto de la flota en una sola petición, para que el mapa arranque
           poblado antes del primer evento en vivo.
Lo usan    FleetSnapshotController.
Declara    `@Service public class SnapshotDeFlota`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 snapshot, 3 reconstruir.
Terminaste SnapshotDeFlotaTests pasa entera. Al terminar, borra este comentario.
Concepto   Camino rápido y camino de recuperación. Siempre se lee de Redis; Postgres solo entra
           cuando Redis viene vacío, por ejemplo después de reiniciarse.
*/
@Service
public class SnapshotDeFlota {

    /*
    1 · Campos y constructor
    Campos    UltimasPosiciones cache y UltimasDelHistorial historial, los dos `private final`.
    */

    /*
    2 · snapshot
    Firma     public Mono<List<UltimaPosicion>> snapshot()
    Devuelve  Las últimas posiciones, una por vehículo con señal. Lista vacía si nadie publicó
              nunca. El error de Redis o de Postgres, tal cual.
    Hace      1. List<UltimaPosicion> enCache: cache.todas().collectList().
              2. Si no está vacía, la devuelve: es el camino normal.
              3. Si está vacía, Mono.defer(this::reconstruir).
    Operadores
      .collectList()
          Junta todos los elementos del Flux en un Mono de lista. Vacío da una lista vacía, no
          un Mono vacío.
      .flatMap(lista -> lista.isEmpty() ? reconstruir() : Mono.just(lista))
          Elige el camino según lo que trajo Redis.
    Ojo       No filtres por estado del vehículo: lo que decide si aparece es tener clave en Redis
              (V-WPT-11 pregunta si un retirado debería verse).
    Sin decidir G-WPT-009: además de ante un snapshot vacío, ¿también al arrancar? Y G-WPT-046: con
              Redis caído (no vacío), hoy sale el error; servir desde Postgres sería la otra opción.
    */

    /*
    3 · reconstruir
    Firma     private Mono<List<UltimaPosicion>> reconstruir()
    Hace      1. List<UltimaPosicion> recuperadas: historial.ultimaPorVehiculo().collectList().
              2. cache.guardarTodas(recuperadas) y, cuando termina, devuelve recuperadas.
    Pista     .flatMap(lista -> cache.guardarTodas(lista).thenReturn(lista))
    Sin decidir G-WPT-038: dos peticiones simultáneas con Redis vacío reconstruyen las dos; nada lo
              impide hoy. G-WPT-019: si entretanto llegó una posición más nueva, el repoblado la
              pisa con la vieja de Postgres.
    */
}
