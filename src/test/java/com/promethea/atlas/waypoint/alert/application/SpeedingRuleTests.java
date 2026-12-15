package com.promethea.atlas.waypoint.alert.application;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · SpeedingRuleTests
Qué es     Prueba unitaria de la regla SPEEDING, con los puertos simulados.
Corre con  `./mvnw test -Dtest=SpeedingRuleTests`
Terminaste Las cinco pruebas pasan. Al terminar, borra este comentario.
Igual a    IngestaDeTelemetriaTests, en telemetry/application.
*/
class SpeedingRuleTests {

    /*
    0 · Preparación común
    Campos    mock(ZonasDelVehiculo.class), mock(EstadoDeVentanas.class) y la regla con new y un
              AlertasProperties con lecturasDeExceso 3 y limiteGlobalKmh 80. Un PosicionEvaluada
              con valores fijos y velocidad 100.
    @BeforeEach  zonas.situacion(...) devuelve Mono.just(new SituacionEnZona(false, false, null)).
    */

    /*
    1 · lecturasSobreElLimiteHastaLlegarANDanUnaCandidata   (criterio 1)
    Prepara   ventanas.sumarExceso(vehicleId) devuelve Mono.just(3L).
    Comprueba StepVerifier: expectNextMatches(c -> c.type() == SPEEDING) y verifyComplete().
    */
    @Test
    void lecturasSobreElLimiteHastaLlegarANDanUnaCandidata() {}

    /*
    2 · conMenosDeNLecturasNoHayCandidata
    Prepara   ventanas.sumarExceso(vehicleId) devuelve Mono.just(2L).
    Comprueba StepVerifier: verifyComplete() sin ningún valor.
    */
    @Test
    void conMenosDeNLecturasNoHayCandidata() {}

    /*
    3 · bajarDelLimiteReiniciaLaVentana
    Prepara   Velocidad 60 con límite global 80, y ventanas.reiniciar(...) devolviendo Mono.empty().
    Comprueba verifyComplete() y verify(ventanas).reiniciar(vehicleId, SPEEDING).
    */
    @Test
    void bajarDelLimiteReiniciaLaVentana() {}

    /*
    4 · elLimiteDeLaGeocercaGanaAlGlobal   (camino de error 6, la mitad decidida)
    Prepara   zonas.situacion(...) devuelve SituacionEnZona con limiteKmh 120 y velocidad 100.
    Comprueba Reinicia la ventana: 100 no pasa 120, aunque pase el global de 80.
    */
    @Test
    void elLimiteDeLaGeocercaGanaAlGlobal() {}

    /*
    5 · sinLimiteNiGlobalNoSeEvalua   (camino de error 6)
    Prepara   AlertasProperties con limiteGlobalKmh nulo y zona sin límite.
    Comprueba verifyComplete() y verifyNoInteractions(ventanas).
    Sin decidir G-WPT-006: el valor global no existe.
    */
    @Test
    void sinLimiteNiGlobalNoSeEvalua() {}
}
