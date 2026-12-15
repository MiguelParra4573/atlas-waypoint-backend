package com.promethea.atlas.waypoint.alert.application;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · DeliveryDelayedRuleTests
Qué es     Prueba unitaria de la regla DELIVERY_DELAYED, con EntregasVigiladas simulado.
Corre con  `./mvnw test -Dtest=DeliveryDelayedRuleTests`
Terminaste Las tres pruebas pasan. Al terminar, borra este comentario.
Igual a    IngestaDeTelemetriaTests, en telemetry/application.
*/
class DeliveryDelayedRuleTests {

    /*
    0 · Preparación común
    Campos    mock(EntregasVigiladas.class) y la regla con new. Un PosicionEvaluada con ts fija.
    */

    /*
    1 · ventanaVencidaDaCandidataConLaEntrega   (criterio 8)
    Prepara   activaDe(vehicleId) devuelve una EntregaVigilada con plannedEnd una hora antes de
              ts y entregada en false.
    Comprueba La candidata es de tipo DELIVERY_DELAYED y su deliveryId es el de la entrega.
    */
    @Test
    void ventanaVencidaDaCandidataConLaEntrega() {}

    /*
    2 · entregaDentroDeVentanaNoDaCandidata
    Prepara   plannedEnd una hora después de ts.
    Comprueba verifyComplete() sin valores.
    */
    @Test
    void entregaDentroDeVentanaNoDaCandidata() {}

    /*
    3 · sinEntregaActivaNoDaCandidata
    Prepara   activaDe(vehicleId) devuelve Mono.empty().
    Comprueba verifyComplete() sin valores.
    Sin decidir G-WPT-024: una entrega PENDING cuyo vehículo no publica no llega a esta regla.
    */
    @Test
    void sinEntregaActivaNoDaCandidata() {}
}
