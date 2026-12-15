package com.promethea.atlas.waypoint.alert.infrastructure.cache;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · EstadoDeVentanasRedisTests
Qué es     Prueba de integración del adaptador contra un Redis real en Testcontainers.
Corre con  `./mvnw verify`, con Podman encendido.
Terminaste Las cuatro pruebas pasan. Al terminar, borra este comentario.
Concepto   Sobrevivir a un reinicio. Se prueba creando un segundo adaptador sobre el mismo Redis
           y viendo que lee lo que escribió el primero: el estado no estaba en su memoria.
Antes      Un contenedor de Redis en TestcontainersConfiguration, con @ServiceConnection.
*/
class EstadoDeVentanasRedisTests {

    /*
    0 · Preparación común
    Campos    @Autowired ReactiveStringRedisTemplate y un EstadoDeVentanasRedis con new sobre él.
    @BeforeEach  Borra las claves de la prueba.
    */

    /*
    1 · sumarExcesoCuentaLecturasSeguidas
    Ejecuta   Tres llamadas seguidas para el mismo vehículo.
    Comprueba Devuelven 1, 2 y 3.
    */
    @Test
    void sumarExcesoCuentaLecturasSeguidas() {}

    /*
    2 · inicioDeParadaConservaLaPrimeraMarca
    Ejecuta   Dos llamadas con horas distintas.
    Comprueba La segunda devuelve la hora de la primera.
    */
    @Test
    void inicioDeParadaConservaLaPrimeraMarca() {}

    /*
    3 · reiniciarBorraLaVentana
    Ejecuta   sumarExceso, reiniciar(vehicleId, SPEEDING) y sumarExceso otra vez.
    Comprueba La última devuelve 1.
    */
    @Test
    void reiniciarBorraLaVentana() {}

    /*
    4 · laVentanaSobreviveAUnaInstanciaNueva   (criterio 7)
    Ejecuta   Dos sumarExceso con un adaptador, y uno con un adaptador nuevo.
    Comprueba El tercero devuelve 3.
    */
    @Test
    void laVentanaSobreviveAUnaInstanciaNueva() {}
}
