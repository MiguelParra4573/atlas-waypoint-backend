package com.promethea.atlas.waypoint.kpi.infrastructure.cache;

/*
ESQUELETO · RedisCacheDeKpis
Qué es     Adaptador de CacheDeKpis: guarda los Kpis como JSON en Redis con vencimiento.
Declara    `@Component public class RedisCacheDeKpis implements CacheDeKpis`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 clave, 3 leer, 4 guardar.
Terminaste KpiControllerTests.dosPeticionesSeguidasDanLoMismo pasa. Al terminar, borra este
           comentario.
Ojo        Redis todavía no está en el build: lo agrega la Fase 4, con P09 y P10
           (spring-boot-starter-data-redis-reactive y un Redis en TestcontainersConfiguration).
           Escribe esta clase después de esa fase; hasta entonces no compila, y por eso no lleva
           @Component todavía.
*/
public class RedisCacheDeKpis {

    /*
    1 · Campos y constructor
    Campos    private final ReactiveStringRedisTemplate redis;  lo crea Spring Boot
              private final JsonMapper json;  de tools.jackson.databind.json
    */

    /*
    2 · clave
    Firma     private static String clave(RangoDeKpis rango)
    Devuelve  "kpis:" + rango.desde() + ":" + rango.hasta(). Un rango, una clave: cambiar el rango
              obliga a recalcular los cuatro (criterio 7).
    */

    /*
    3 · leer
    Firma     @Override public Mono<Kpis> leer(RangoDeKpis rango)
    Hace      redis.opsForValue().get(clave(rango)) y, si vino, json.readValue(texto, Kpis.class).
              Si la clave venció, get termina vacío y leer también.
    */

    /*
    4 · guardar
    Firma     @Override public Mono<Void> guardar(Kpis kpis, Duration vigencia)
    Hace      redis.opsForValue().set(clave(kpis.rango()), json.writeValueAsString(kpis),
              vigencia).then().
    Por qué   SET con vencimiento: Redis borra la clave solo a los 30 s, sin barridos propios.
    */
}
