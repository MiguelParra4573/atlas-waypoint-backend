package com.promethea.atlas.waypoint.alert.infrastructure.messaging;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · KafkaPublicadorDeAlertasTests
Qué es     Prueba de integración con Kafka embebido: publica una alerta y la lee del topic.
Corre con  `./mvnw verify`, con Podman encendido por Postgres. Kafka va embebido, nunca en
           Testcontainers.
Terminaste Las dos pruebas pasan. Al terminar, borra este comentario.
Igual a    TelemetriaConsumerTests, en telemetry/infrastructure/messaging.
*/
class KafkaPublicadorDeAlertasTests {

    /*
    0 · Preparación común
    Anota     @Import({TestcontainersConfiguration.class, KafkaDePrueba.class}) y @SpringBootTest.
    Campos    @Autowired KafkaPublicadorDeAlertas, KafkaAdmin y ConsumerFactory<String, String>.
    @BeforeEach  Crea alerts.events con 6 particiones.
    */

    /*
    1 · publicaConLaClaveVehicleId   (criterio 1)
    Ejecuta   publicar con una Alert de SPEEDING.
    Comprueba El registro leído tiene como clave el vehicleId.
    */
    @Test
    void publicaConLaClaveVehicleId() {}

    /*
    2 · elCuerpoCumpleElContrato
    Ejecuta   publicar con una Alert de DELIVERY_DELAYED y otra de SPEEDING.
    Comprueba Los dos JSON tienen schemaVersion 1 y los siete campos de
              contracts/events/alert/alerts.events.v1.json; deliveryId es nulo en el segundo.
    */
    @Test
    void elCuerpoCumpleElContrato() {}
}
