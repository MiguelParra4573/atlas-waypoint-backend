package com.promethea.atlas.waypoint.alert;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · DeteccionDeAlertasIntegracionTests
Qué es     Prueba de punta a punta del motor: posiciones entran a DeteccionDeAlertas y las
           alertas quedan en Postgres. Redis y Kafka, con lo que decidas en sus pruebas.
Corre con  `./mvnw verify`, con Podman encendido. Kafka va embebido (KafkaDePrueba), nunca en
           Testcontainers.
Terminaste Las cuatro pruebas pasan. Al terminar, borra este comentario.
Concepto   Episodio. Muchas lecturas seguidas con la misma condición son una sola alerta. La
           prueba manda veinte y cuenta filas.
*/
class DeteccionDeAlertasIntegracionTests {

    /*
    0 · Preparación común
    Anota     @Import({TestcontainersConfiguration.class, KafkaDePrueba.class}) y @SpringBootTest
              con waypoint.alertas.lecturas-de-exceso=3, limite-global-kmh=80 y severidades
              para los tipos probados.
    Campos    @Autowired DeteccionDeAlertas, AlertRepository, DatabaseCleaner y VehicleRepository.
    @BeforeEach  Limpia la base y guarda un vehículo.
    */

    /*
    1 · veinteLecturasDeExcesoDejanUnaFila   (criterios 1 y 2)
    Ejecuta   Veinte posiciones a 100 km/h con ts crecientes.
    Comprueba Una fila SPEEDING; lastSeenAt avanzó y triggeredAt es el de la primera.
    */
    @Test
    void veinteLecturasDeExcesoDejanUnaFila() {}

    /*
    2 · unEpisodioNuevoTrasResolverCreaOtraAlerta   (criterio 3)
    Ejecuta   El episodio anterior, la alerta pasada a RESOLVED con AlertRepository, y otro
              episodio igual.
    Comprueba Dos filas SPEEDING: una RESOLVED y una ACTIVE.
    */
    @Test
    void unEpisodioNuevoTrasResolverCreaOtraAlerta() {}

    /*
    3 · cadaTipoDeAlertaDeLasLecturasCreaUnaAlerta   (criterio 1)
    Ejecuta   Lecturas que provocan SPEEDING, GEOFENCE_EXIT, LONG_STOP y DELIVERY_DELAYED.
    Comprueba Exactamente una fila por tipo. NO_SIGNAL queda fuera: G-WPT-036.
    */
    @Test
    void cadaTipoDeAlertaDeLasLecturasCreaUnaAlerta() {}

    /*
    4 · soloLasDeEntregaTienenDeliveryId   (criterio 8)
    Ejecuta   Lo mismo que la prueba 3.
    Comprueba delivery_id no nulo solo en la fila DELIVERY_DELAYED.
    */
    @Test
    void soloLasDeEntregaTienenDeliveryId() {}
}
