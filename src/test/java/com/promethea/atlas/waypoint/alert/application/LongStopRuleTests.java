package com.promethea.atlas.waypoint.alert.application;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · LongStopRuleTests
Qué es     Prueba unitaria de la regla LONG_STOP, con los puertos simulados.
Corre con  `./mvnw test -Dtest=LongStopRuleTests`
Terminaste Las cinco pruebas pasan. Al terminar, borra este comentario.
Igual a    IngestaDeTelemetriaTests, en telemetry/application.
*/
class LongStopRuleTests {

    /*
    0 · Preparación común
    Campos    mock(EntregasVigiladas.class), mock(EstadoDeVentanas.class) y la regla con new y
              paradaMinima de 10 minutos. Un punto de entrega con radio de 100 metros.
    */

    /*
    1 · paradaLargaFueraDeUnPuntoDaCandidata   (criterio 4, la mitad que sí alerta)
    Prepara   Velocidad 0, el punto a 200 metros, e inicioDeParada devuelve 11 minutos antes.
    Comprueba expectNextMatches(c -> c.type() == LONG_STOP) y verifyComplete().
    */
    @Test
    void paradaLargaFueraDeUnPuntoDaCandidata() {}

    /*
    2 · paradaDentroDelRadioNoDaCandidata   (criterio 4, la mitad que no alerta)
    Prepara   La misma parada, pero a 50 metros del punto.
    Comprueba verifyComplete() sin valores y verify(ventanas, never()).inicioDeParada(any(), any()).
    */
    @Test
    void paradaDentroDelRadioNoDaCandidata() {}

    /*
    3 · paradaCortaNoDaCandidata
    Prepara   inicioDeParada devuelve 3 minutos antes.
    Comprueba verifyComplete() sin valores.
    */
    @Test
    void paradaCortaNoDaCandidata() {}

    /*
    4 · moverseReiniciaLaMarca
    Prepara   Velocidad 40.
    Comprueba verify(ventanas).reiniciar(vehicleId, LONG_STOP) y verifyComplete().
    */
    @Test
    void moverseReiniciaLaMarca() {}

    /*
    5 · sinTiempoMinimoNoSeEvalua
    Prepara   AlertasProperties con paradaMinima nulo.
    Comprueba verifyComplete() y verifyNoInteractions(entregas, ventanas).
    Sin decidir G-WPT-034: X no tiene valor.
    */
    @Test
    void sinTiempoMinimoNoSeEvalua() {}
}
