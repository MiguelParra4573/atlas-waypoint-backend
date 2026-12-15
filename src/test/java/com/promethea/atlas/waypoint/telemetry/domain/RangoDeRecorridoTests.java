package com.promethea.atlas.waypoint.telemetry.domain;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · RangoDeRecorridoTests
Qué es     Prueba unitaria de cómo se resuelve el rango del recorrido, sin Spring.
Corre con  `./mvnw test -Dtest=RangoDeRecorridoTests`
Terminaste Las cinco pruebas pasan. Al terminar, borra este comentario.
Pista      AHORA = OffsetDateTime.parse("2026-12-15T10:00:00Z") y DOS_HORAS = Duration.ofHours(2)
           como constantes de la clase.
*/
class RangoDeRecorridoTests {

    /*
    1 · sinRangoCubreLasUltimasDosHoras   (criterio 4)
    Ejecuta   resolver(null, null, AHORA, DOS_HORAS, null)
    Comprueba desde es AHORA menos 2 horas y hasta es AHORA.
    */
    @Test
    void sinRangoCubreLasUltimasDosHoras() {}

    /*
    2 · conSoloDesdeTerminaAhora
    Comprueba resolver(AHORA.minusHours(5), null, ...) termina en AHORA.
    */
    @Test
    void conSoloDesdeTerminaAhora() {}

    /*
    3 · rangoInvertidoFalla   (camino de error 2)
    Comprueba assertThatThrownBy con hasta anterior a desde: RangoInvalidoException. También con
              desde igual a hasta.
    */
    @Test
    void rangoInvertidoFalla() {}

    /*
    4 · rangoQuePasaDelMaximoFalla   (criterio 3, camino de error 1)
    Ejecuta   Un rango de 3 horas con maximo Duration.ofHours(2).
    Comprueba RangoInvalidoException.
    Sin decidir G-WPT-041: el máximo real no existe. La prueba usa uno inventado para probar el
              mecanismo, no el número.
    */
    @Test
    void rangoQuePasaDelMaximoFalla() {}

    /*
    5 · sinMaximoAceptaCualquierRango
    Comprueba Un rango de 30 días con maximo null no falla.
    */
    @Test
    void sinMaximoAceptaCualquierRango() {}
}
