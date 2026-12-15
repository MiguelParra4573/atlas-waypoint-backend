package com.promethea.atlas.waypoint.kpi.domain;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · TiempoDetenidoTests
Qué es     Prueba unitaria del KPI 3, con muestras escritas a mano.
Corre con  `./mvnw test -Dtest=TiempoDetenidoTests`
Terminaste Las cuatro pruebas pasan. Al terminar, borra este comentario.
Pista      Un ayudante privado muestra(vehiculo, segundo, velocidad) que arme la MuestraDePosicion
           con ts = 2026-12-15T10:00Z más esos segundos.
*/
class TiempoDetenidoTests {

    /*
    1 · cuentaParadasCortas   (criterio 6)
    Prepara   Un vehículo: velocidad 0 en el segundo 0, 50 en el 60. Es una parada de un minuto,
              más corta que cualquier umbral de LONG_STOP.
    Comprueba sumar da 1 minuto.
    */
    @Test
    void cuentaParadasCortas() {}

    /*
    2 · noMezclaVehiculos
    Prepara   Vehículo A detenido en el segundo 0, y vehículo B con su primera lectura en el 300.
    Comprueba sumar da cero: entre A y B no hay intervalo.
    */
    @Test
    void noMezclaVehiculos() {}

    /*
    3 · ordenaPorHoraAntesDeSumar
    Prepara   Las muestras de un vehículo desordenadas.
    Comprueba El mismo resultado que con las ordenadas.
    */
    @Test
    void ordenaPorHoraAntesDeSumar() {}

    /*
    4 · sinVelocidadNoCuentaComoDetenido
    Comprueba Una muestra con speedKmh nulo no suma tiempo detenido; detenida() es false.
    */
    @Test
    void sinVelocidadNoCuentaComoDetenido() {}
}
