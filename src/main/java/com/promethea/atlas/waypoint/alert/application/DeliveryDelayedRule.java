package com.promethea.atlas.waypoint.alert.application;

import org.springframework.stereotype.Component;

/*
ESQUELETO · DeliveryDelayedRule
Qué es     Regla DELIVERY_DELAYED (etapa 4 de P14): la ventana planificada venció y la entrega no
           está entregada. Es la regla degradada, sin ETA (G-WPT-007).
Declara    `@Component public class DeliveryDelayedRule implements AlertRule`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 tipo, 3 evaluar.
Terminaste DeliveryDelayedRuleTests pasa entera. Al terminar, borra este comentario.
*/
@Component
public class DeliveryDelayedRule {

    /*
    1 · Campos y constructor
    Campos    private final EntregasVigiladas entregas;
    */

    /*
    2 · tipo
    Firma     @Override public AlertType tipo()
    Hace      Devuelve AlertType.DELIVERY_DELAYED.
    */

    /*
    3 · evaluar
    Firma     @Override public Mono<Candidata> evaluar(PosicionEvaluada posicion)
    Hace      1. EntregaVigilada entrega: entregas.activaDe(vehicleId). Vacía si no tiene.
              2. Si no está entregada y posicion.ts() es posterior a plannedEnd,
                 Candidata.deEntrega(vehicleId, entrega.deliveryId()).
    Por qué   La hora es la de la lectura y no la del reloj: así la regla se prueba sin fijar la
              hora del sistema.
    Sin decidir G-WPT-024: una entrega PENDING cuyo vehículo nunca publica no llega a esta regla.
              El paso de la entrega a DELAYED es de P13, no de aquí.
    */
}
