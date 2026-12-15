package com.promethea.atlas.waypoint.alert.application;

import org.springframework.stereotype.Component;

/*
ESQUELETO · SpeedingRule
Qué es     Regla SPEEDING (etapa 1 de P14): sobre el límite en N lecturas seguidas.
Declara    `@Component public class SpeedingRule implements AlertRule`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 tipo, 3 evaluar.
Terminaste SpeedingRuleTests pasa entera. Al terminar, borra este comentario.
*/
@Component
public class SpeedingRule {

    /*
    1 · Campos y constructor
    Campos    ZonasDelVehiculo zonas, EstadoDeVentanas ventanas y AlertasProperties propiedades,
              `private final`.
    */

    /*
    2 · tipo
    Firma     @Override public AlertType tipo()
    Hace      Devuelve AlertType.SPEEDING.
    */

    /*
    3 · evaluar
    Firma     @Override public Mono<Candidata> evaluar(PosicionEvaluada posicion)
    Hace      1. Si posicion.speedKmh() o propiedades.lecturasDeExceso() es nulo, Mono.empty().
              2. SituacionEnZona situacion: zonas.situacion(vehicleId, posicion.punto()).
              3. Integer limite: situacion.limiteKmh() si no es nulo; si no,
                 propiedades.limiteGlobalKmh(). Si los dos son nulos, Mono.empty().
              4. Si la velocidad no pasa el límite: ventanas.reiniciar(vehicleId, SPEEDING) y
                 Mono.empty().
              5. Long seguidas: ventanas.sumarExceso(vehicleId).
              6. Si seguidas >= lecturasDeExceso, Candidata.de(vehicleId, SPEEDING); si no, vacío.
    Operadores
      zonas.situacion(...).flatMap(situacion -> ...)
          Cada paso que vuelve a preguntar algo, a Redis o a fleet, es otro flatMap.
      .then(Mono.empty())
          Para el paso 4: espera al reinicio y termina sin candidata.
    Sin decidir G-WPT-034: N no tiene valor, y sin él la regla no se evalúa. G-WPT-006: lo mismo
              con el límite global cuando la geocerca no tiene uno.
    Ojo       Reevaluar la misma lectura suma dos veces (G-WPT-019): no es idempotente.
    */
}
