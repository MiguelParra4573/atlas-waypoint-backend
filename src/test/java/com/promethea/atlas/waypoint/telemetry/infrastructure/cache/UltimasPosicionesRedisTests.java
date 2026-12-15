package com.promethea.atlas.waypoint.telemetry.infrastructure.cache;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · UltimasPosicionesRedisTests
Qué es     Prueba de integración del adaptador con Redis real en Testcontainers.
Corre con  `./mvnw verify`, con Podman encendido.
Terminaste Las tres pruebas pasan. Al terminar, borra este comentario.
*/
class UltimasPosicionesRedisTests {

    /*
    0 · Preparación común
    Anota     @Import({TestcontainersConfiguration.class, RedisDePrueba.class}) y
              @SpringBootTest(properties = "waypoint.telemetry.ttl-ultima-posicion=2s"), para que
              la expiración se vea en segundos.
    Campos    @Autowired UltimasPosicionesRedis y ReactiveStringRedisTemplate.
    @BeforeEach  redis.execute(c -> c.serverCommands().flushAll()).blockLast(): Redis vacío.
    */

    /*
    1 · guardaYLeeLasMismas
    Ejecuta   guardarTodas con dos posiciones, una con speedKmh y headingDeg nulos.
    Comprueba todas() devuelve las dos, iguales a las guardadas, nulos incluidos.
    */
    @Test
    void guardaYLeeLasMismas() {}

    /*
    2 · laExpiradaNoAparece   (criterio 3, regla 3)
    Ejecuta   guardarTodas con una; espera 3 segundos.
    Comprueba todas() viene vacío.
    Pista     Thread.sleep(3000) basta aquí: es una prueba, no el camino reactivo.
    */
    @Test
    void laExpiradaNoAparece() {}

    /*
    3 · cadaClaveLlevaElTtl   (regla 4)
    Ejecuta   guardarTodas con una.
    Comprueba redis.getExpire(UltimasPosicionesRedis.clave(id)) es mayor que cero y no pasa de
              2 segundos.
    */
    @Test
    void cadaClaveLlevaElTtl() {}
}
