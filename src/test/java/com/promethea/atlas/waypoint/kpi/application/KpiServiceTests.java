package com.promethea.atlas.waypoint.kpi.application;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · KpiServiceTests
Qué es     Prueba unitaria del caso de uso, con los cuatro puertos simulados y la hora fija.
Corre con  `./mvnw test -Dtest=KpiServiceTests`
Terminaste Las cuatro pruebas pasan. Al terminar, borra este comentario.
Igual a    AuthServiceTests, en security.
*/
class KpiServiceTests {

    /*
    0 · Preparación común
    Campos    Los cuatro puertos con mock(...), Clock.fixed(...) y el servicio con new.
    @BeforeEach  entregas devuelve (3, 4); historial, dos muestras de un vehículo detenido un
              minuto; flota, (2, 5); cache.leer, Mono.empty(); cache.guardar, Mono.empty().
    */

    /*
    1 · sinCacheCalculaYGuarda
    Comprueba Los cuatro valores en el Kpis, calculadoEn es la hora fija, y
              verify(cache).guardar(kpis, Duration.ofSeconds(30)).
    */
    @Test
    void sinCacheCalculaYGuarda() {}

    /*
    2 · conCacheNoAgregaNada   (criterio 2)
    Prepara   cache.leer devuelve un Kpis ya calculado.
    Comprueba Devuelve ese mismo, y verifyNoInteractions(entregas, historial, flota).
    */
    @Test
    void conCacheNoAgregaNada() {}

    /*
    3 · losCuatroUsanElMismoRango   (criterio 7, regla 1)
    Comprueba verify(entregas).cumplimiento(rango) y verify(historial).muestras(rango) con el
              mismo rango que se pidió.
    */
    @Test
    void losCuatroUsanElMismoRango() {}

    /*
    4 · siLaBaseFallaElErrorSale
    Prepara   entregas devuelve Mono.error(new IllegalStateException("sin conexión")).
    Comprueba expectError(IllegalStateException.class), y nunca guardar.
    */
    @Test
    void siLaBaseFallaElErrorSale() {}
}
