package com.promethea.atlas.waypoint.common.observabilidad;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · CorrelationIdTests
Qué es     Prueba unitaria de la validación del correlationId, sin Spring.
Corre con  `./mvnw test -Dtest=CorrelationIdTests`
Terminaste Las dos pruebas pasan. Al terminar, borra este comentario.
*/
class CorrelationIdTests {

    /*
    1 · unUuidEsValido
    Comprueba esValido(UUID.randomUUID().toString()) y esValido("pedido-42") son true.
    */
    @Test
    void unUuidEsValido() {}

    /*
    2 · rechazaLoQuePodriaEnsuciarElLog
    Comprueba false con null, con "", con 65 letras ("a".repeat(65)), con "a\nINFO falso" y con
              "id con espacios".
    */
    @Test
    void rechazaLoQuePodriaEnsuciarElLog() {}
}
