package com.promethea.atlas.waypoint.fleet.application;

import org.springframework.stereotype.Service;

/*
ESQUELETO · ZonasDeVehiculos
Qué es     Caso de uso de fleet para P14: dónde está un punto respecto de las geocercas de un
           vehículo. Reusa Polygon.contiene, el ray casting que ya escribiste en P03.
Lo usan    ZonasDelVehiculoAdapter, de alert.
Declara    `@Service public class ZonasDeVehiculos`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 situacion.
Terminaste ZonasDeVehiculosTests pasa entera. Al terminar, borra este comentario.
*/
@Service
public class ZonasDeVehiculos {

    /*
    1 · Campos y constructor
    Campos    GeocercasVigentesStore geocercas y PolygonFormat formato, `private final`.
    */

    /*
    2 · situacion
    Firma     public Mono<SituacionEnZonas> situacion(UUID vehicleId, double lat, double lon)
    Hace      1. List<Geofence> vigentes: geocercas.vigentesPara(vehicleId), juntadas en una lista.
              2. Si está vacía: new SituacionEnZonas(false, false, null).
              3. Vertex punto: con lat y lon.
              4. La primera geocerca cuyo formato.leer(polygon()).contiene(punto) sea true.
              5. Si hay una: new SituacionEnZonas(true, true, su speedLimitKmh()). Si no hay
                 ninguna: new SituacionEnZonas(true, false, null).
    Operadores
      .collectList().map(vigentes -> ...)
          Junta el Flux en un Mono<List>: los pasos 2 a 5 son código común sobre la lista.
    Sin decidir El motor no debe consultar Postgres por mensaje (regla 6 de P14): estas geocercas
              irán a una caché en Redis que P03 invalida al escribir. El cliente de Redis llega con
              la Fase 4; hasta entonces, cada llamada consulta la base.
    */
}
