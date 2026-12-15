package com.promethea.atlas.waypoint.delivery.domain;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · DistanciaTests
Qué es     Prueba unitaria de la distancia y del radio de un punto, sin Spring.
Corre con  `./mvnw test -Dtest=DistanciaTests`
Terminaste Las dos pruebas pasan. Al terminar, borra este comentario.
Pista      Para comparar decimales: assertThat(x).isCloseTo(111_195, within(10.0)). Un grado de
           latitud son unos 111 195 metros, así que 0,001 grados son unos 111 metros.
*/
class DistanciaTests {

    /*
    1 · unGradoDeLatitud
    Comprueba Distancia.metros(0, 0, 1, 0) da 111 195 metros con un margen de 10, y del mismo
              punto a sí mismo da 0.
    */
    @Test
    void unGradoDeLatitud() {}

    /*
    2 · contieneSoloDentroDelRadio
    Prepara   Location.nueva("Almacén", new BigDecimal("-12.000000"),
              new BigDecimal("-77.000000"), 150).
    Comprueba contiene da true a 0,001 grados de latitud (unos 111 m) y false a 0,002 (unos 222 m).
    */
    @Test
    void contieneSoloDentroDelRadio() {}
}
