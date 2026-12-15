package com.promethea.atlas.waypoint.alert.application;

import org.springframework.stereotype.Service;

/*
ESQUELETO · DeteccionDeAlertas
Qué es     Caso de uso de P14: evalúa las reglas con cada posición y crea una alerta por episodio.
Lo usan    IngestaDeTelemetria, de telemetry, en el punto de extensión de su pieza 2: después de
           guardar una posición ACEPTADA, llama a evaluar con un PosicionEvaluada.
Declara    `@Service public class DeteccionDeAlertas`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 evaluar, 3 registrar, 4 crear.
Terminaste DeteccionDeAlertasTests pasa entera. Al terminar, borra este comentario.
Concepto   Deduplicación en dos capas. El caso de uso pregunta si ya hay una abierta, y el índice
           único parcial de la base lo garantiza aunque dos lecturas lleguen a la vez.
*/
@Service
public class DeteccionDeAlertas {

    /*
    1 · Campos y constructor
    Campos    List<AlertRule> reglas, AlertStore alertas, PublicadorDeAlertas publicador y
              AlertasProperties propiedades, `private final`.
    */

    /*
    2 · evaluar
    Firma     public Mono<Void> evaluar(PosicionEvaluada posicion)
    Hace      1. Recorre las reglas una tras otra y junta las candidatas.
              2. Llama a registrar con cada candidata.
    Operadores
      Flux.fromIterable(reglas).concatMap(regla -> regla.evaluar(posicion))
          concatMap en orden y de a una: dos reglas no escriben a la vez sobre Redis.
      .concatMap(this::registrar).then()
    Sin decidir G-WPT-036: NO_SIGNAL no llega con una posición sino con la expiración en Redis, y
              no hay disparador decidido. Cuando lo haya, llamará a registrar con su candidata.
    */

    /*
    3 · registrar
    Firma     private Mono<Void> registrar(Candidata candidata)
    Hace      1. Alert abierta: alertas.buscarAbierta(vehicleId, type).
              2. Si existe: alertas.guardar(abierta), que refresca lastSeenAt, y termina. No publica.
              3. Si no existe: crear(candidata).
    Operadores
      .flatMap(abierta -> alertas.guardar(abierta).then())
      .switchIfEmpty(Mono.defer(() -> crear(candidata)))
    Por qué   lastSeenAt es @LastModifiedDate: cualquier save lo pone en la hora actual.
    Sin decidir G-WPT-037: quién pasa la alerta a RESOLVED cuando la condición cesa. Sin eso, el
              siguiente episodio se toma como repetición del anterior.
    */

    /*
    4 · crear
    Firma     private Mono<Void> crear(Candidata candidata)
    Hace      1. AlertSeverity severidad: propiedades.severidades().get(type). Si no hay, vacío.
              2. Alert nueva: Alert.deEntrega si hay deliveryId; si no, Alert.nueva.
              3. alertas.guardar(nueva) y, con la guardada, publicador.publicar(guardada).
              4. Si guardar falla con DuplicateKeyException, otra lectura la creó primero: busca
                 la abierta y la guarda, como el paso 2 de registrar.
    Operadores
      .onErrorResume(DuplicateKeyException.class, error -> ...)
          Solo ese error: cualquier otro sale tal cual.
    Sin decidir G-WPT-035: sin severidad para el tipo, la alerta no se crea. G-WPT-046: si publicar
              falla después de guardar, la alerta queda sin publicar. G-WPT-023: el empuje al
              sink del SSE.
    */
}
