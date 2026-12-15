package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · TelemetryEventTests
Qué es     Prueba unitaria de la conversión del mensaje a Position, sin Spring.
Corre con  `./mvnw test -Dtest=TelemetryEventTests`
Terminaste Las tres pruebas pasan. Al terminar, borra este comentario.
*/
class TelemetryEventTests {

    /*
    1 · convierteLosTiposDeLaColumna
    Prepara   Un evento completo con headingDeg 359.6 y ts Instant.parse("2026-12-15T10:00:00Z").
    Comprueba aPosicion() da ts en UTC, lat y lon como BigDecimal y headingDeg 360.
    */
    @Test
    void convierteLosTiposDeLaColumna() {}

    /*
    2 · otraVersionEsInvalida   (camino de error 1)
    Comprueba Con schemaVersion 2, assertThatThrownBy(evento::aPosicion)
              .isInstanceOf(MensajeInvalidoException.class).
    */
    @Test
    void otraVersionEsInvalida() {}

    /*
    3 · sinCampoObligatorioEsInvalido   (camino de error 1)
    Comprueba MensajeInvalidoException si falta vehicleId, y también si falta ts. Sin speedKmh ni
              headingDeg es válido: esas columnas aceptan nulo.
    */
    @Test
    void sinCampoObligatorioEsInvalido() {}
}
