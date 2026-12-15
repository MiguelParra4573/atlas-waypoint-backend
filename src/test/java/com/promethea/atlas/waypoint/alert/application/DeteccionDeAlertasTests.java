package com.promethea.atlas.waypoint.alert.application;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · DeteccionDeAlertasTests
Qué es     Prueba unitaria del caso de uso, con las reglas, AlertStore y PublicadorDeAlertas
           simulados.
Corre con  `./mvnw test -Dtest=DeteccionDeAlertasTests`
Terminaste Las seis pruebas pasan. Al terminar, borra este comentario.
Igual a    IngestaDeTelemetriaTests, en telemetry/application.
*/
class DeteccionDeAlertasTests {

    /*
    0 · Preparación común
    Campos    Una regla simulada que devuelve una Candidata, mock(AlertStore.class),
              mock(PublicadorDeAlertas.class) y el caso de uso con new, con
              AlertasProperties cuyas severidades mapean SPEEDING a HIGH.
    */

    /*
    1 · sinAlertaAbiertaCreaYPublica   (criterio 1)
    Prepara   buscarAbierta devuelve Mono.empty(); guardar devuelve la alerta recibida.
    Comprueba verify(publicador).publicar(...) una vez, y guardar con status ACTIVE.
    */
    @Test
    void sinAlertaAbiertaCreaYPublica() {}

    /*
    2 · conAlertaAbiertaActualizaYNoPublica   (criterio 2, camino de error 1)
    Prepara   buscarAbierta devuelve una Alert abierta.
    Comprueba guardar se llama con esa alerta y publicador no se llama nunca.
    */
    @Test
    void conAlertaAbiertaActualizaYNoPublica() {}

    /*
    3 · unaCarreraEnElIndiceSeTrataComoRepeticion   (camino de error 7)
    Prepara   buscarAbierta vacía la primera vez y con la alerta la segunda; el primer guardar
              falla con DuplicateKeyException.
    Comprueba Termina sin error, guarda la abierta y no publica.
    */
    @Test
    void unaCarreraEnElIndiceSeTrataComoRepeticion() {}

    /*
    4 · soloDeliveryDelayedLlevaDeliveryId   (criterio 8)
    Prepara   Una candidata con deliveryId y otra sin él.
    Comprueba La alerta guardada de la primera tiene deliveryId y la de la segunda lo tiene nulo.
    */
    @Test
    void soloDeliveryDelayedLlevaDeliveryId() {}

    /*
    5 · sinSeveridadParaElTipoNoCreaAlerta
    Prepara   AlertasProperties con severidades vacías.
    Comprueba verify(alertas, never()).guardar(any()) y verifyComplete().
    Sin decidir G-WPT-035: no hay severidad por tipo.
    */
    @Test
    void sinSeveridadParaElTipoNoCreaAlerta() {}

    /*
    6 · unaReglaSinCandidataNoTocaLaBase
    Prepara   La regla devuelve Mono.empty().
    Comprueba verifyNoInteractions(alertas, publicador).
    */
    @Test
    void unaReglaSinCandidataNoTocaLaBase() {}
}
