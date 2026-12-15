package com.promethea.atlas.waypoint.alert.application;

import org.springframework.stereotype.Component;

/*
ESQUELETO · LongStopRule
Qué es     Regla LONG_STOP (etapa 3 de P14): casi detenido más de X minutos y fuera del radio de
           todo punto de entrega.
Declara    `@Component public class LongStopRule implements AlertRule`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 tipo, 3 evaluar.
Terminaste LongStopRuleTests pasa entera. Al terminar, borra este comentario.
*/
@Component
public class LongStopRule {

    /*
    1 · Campos y constructor
    Campos    EntregasVigiladas entregas, EstadoDeVentanas ventanas y AlertasProperties
              propiedades, `private final`.
    */

    /*
    2 · tipo
    Firma     @Override public AlertType tipo()
    Hace      Devuelve AlertType.LONG_STOP.
    */

    /*
    3 · evaluar
    Firma     @Override public Mono<Candidata> evaluar(PosicionEvaluada posicion)
    Hace      1. Si propiedades.paradaMinima() es nulo, Mono.empty().
              2. Si no posicion.detenido(): ventanas.reiniciar(vehicleId, LONG_STOP) y vacío.
              3. Boolean enUnPunto: entregas.puntosActivos().any(p -> p.cubre(posicion.punto())).
              4. Si enUnPunto, vacío: es una parada legítima.
              5. OffsetDateTime inicio: ventanas.inicioDeParada(vehicleId, posicion.ts()).
              6. Si entre inicio y posicion.ts() pasó paradaMinima o más, Candidata.de(vehicleId,
                 LONG_STOP); si no, vacío.
    Operadores
      Flux.any(condicion)
          Devuelve un Mono<Boolean>: true apenas un elemento cumple, y deja de leer el resto.
    Sin decidir G-WPT-034: X no tiene valor, y sin él la regla no se evalúa.
    Pista     Duration.between(inicio, posicion.ts()).compareTo(paradaMinima) >= 0
    */
}
