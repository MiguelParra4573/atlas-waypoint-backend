package com.promethea.atlas.waypoint.telemetry.infrastructure.cache;

import org.springframework.stereotype.Component;

/*
ESQUELETO · UltimasPosicionesRedis
Qué es     Adaptador de UltimasPosiciones: un hash de Redis por vehículo, vehicle:{id}:last, con
           los campos ts, lat, lon, speedKmh y headingDeg, todos como texto.
Declara    `@Component public class UltimasPosicionesRedis implements UltimasPosiciones`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 clave, 3 todas, 4 guardarTodas,
           5 aCampos y desdeCampos.
Terminaste UltimasPosicionesRedisTests pasa entera. Al terminar, borra este comentario.
Concepto   TTL. Redis borra solo una clave cuando vence su tiempo de vida. Aquí eso es información:
           una clave que desapareció es un vehículo que lleva 5 minutos sin señal.
*/
@Component
public class UltimasPosicionesRedis {

    /*
    1 · Campos y constructor
    Campos    private final ReactiveStringRedisTemplate redis;  lo crea Spring Boot
              private final Duration ttl;  de TelemetriaProperties.ttlUltimaPosicion()
              private static final String PATRON = "vehicle:*:last";
    */

    /*
    2 · clave
    Firma     static String clave(UUID vehicleId)
    Devuelve  "vehicle:" + vehicleId + ":last".
    */

    /*
    3 · todas
    Firma     @Override public Flux<UltimaPosicion> todas()
    Hace      1. Flux<String> claves: redis.scan con ScanOptions.scanOptions().match(PATRON)
                 .count(500).build().
              2. Por cada clave, Map<Object, Object> campos: redis.opsForHash().entries(clave)
                 .collectMap(Map.Entry::getKey, Map.Entry::getValue).
              3. Si campos viene vacío (la clave venció entre el scan y la lectura), se salta.
              4. Arma la UltimaPosicion con desdeCampos; el vehicleId sale de la clave.
    Ojo       Nunca KEYS: recorre todo Redis de una vez y lo bloquea para todos. SCAN va por partes.
    */

    /*
    4 · guardarTodas
    Firma     @Override public Mono<Void> guardarTodas(List<UltimaPosicion> posiciones)
    Hace      Por cada posición: redis.opsForHash().putAll(clave, aCampos(posicion)), después
              redis.expire(clave, ttl). Termina cuando terminaron todas.
    Pista     Flux.fromIterable(posiciones).flatMap(p -> putAll(clave de p, aCampos(p))
                  .then(redis.expire(clave de p, ttl))).then()
    Ojo       Sin el expire la clave no vence nunca, y el vehículo seguiría en el mapa aunque deje
              de publicar: NO_SIGNAL no dispararía.
    */

    /*
    5 · aCampos y desdeCampos
    Firma     static Map<String, String> aCampos(UltimaPosicion posicion)
              static UltimaPosicion desdeCampos(UUID vehicleId, Map<Object, Object> campos)
    Hace      aCampos: ts con toString(), lat y lon con toPlainString(); speedKmh y headingDeg solo
              si no son nulos. desdeCampos: lo inverso, con OffsetDateTime.parse y new BigDecimal.
    */
}
