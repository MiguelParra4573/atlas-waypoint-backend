package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · EntregasVigiladasAdapterTests
Qué es     Prueba de integración del adaptador contra Postgres en Testcontainers.
Corre con  `./mvnw verify`, con Podman encendido.
Terminaste Las tres pruebas pasan. Al terminar, borra este comentario.
Igual a    FlotaConocidaAdapterTests, en telemetry/infrastructure/persistence.
*/
class EntregasVigiladasAdapterTests {

    /*
    0 · Preparación común
    Anota     @Import(TestcontainersConfiguration.class) y @SpringBootTest.
    Campos    @Autowired EntregasVigiladasAdapter, DatabaseCleaner y los repositorios de vehicle,
              location y delivery que ya usan las pruebas de delivery.
    @BeforeEach  Limpia la base y guarda un vehículo.
    */

    /*
    1 · devuelveLaEntregaActivaDelVehiculo
    Prepara   Una entrega IN_TRANSIT del vehículo y otra DELIVERED.
    Comprueba activaDe devuelve la IN_TRANSIT, con entregada en false.
    */
    @Test
    void devuelveLaEntregaActivaDelVehiculo() {}

    /*
    2 · sinEntregaActivaDevuelveVacio
    Comprueba StepVerifier: verifyComplete() sin valores.
    */
    @Test
    void sinEntregaActivaDevuelveVacio() {}

    /*
    3 · puntosActivosTraeSoloLosActivosConSuRadio
    Prepara   Un punto activo con radio de 100 y uno inactivo.
    Comprueba Un solo PuntoDeEntrega, con ese radio.
    */
    @Test
    void puntosActivosTraeSoloLosActivosConSuRadio() {}
}
