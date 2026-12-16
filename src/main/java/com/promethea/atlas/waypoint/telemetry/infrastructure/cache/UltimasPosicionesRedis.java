package com.promethea.atlas.waypoint.telemetry.infrastructure.cache;

import com.promethea.atlas.waypoint.telemetry.application.TelemetriaProperties;
import com.promethea.atlas.waypoint.telemetry.application.UltimaPosicion;
import com.promethea.atlas.waypoint.telemetry.application.UltimasPosiciones;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class UltimasPosicionesRedis implements UltimasPosiciones {

    /*
    1 · Campos y constructor
    Campos    private final ReactiveStringRedisTemplate redis;  lo crea Spring Boot
              private final Duration ttl;  de TelemetriaProperties.ttlUltimaPosicion()
              private static final String PATRON = "vehicle:*:last";
    */

    private final ReactiveStringRedisTemplate redis;
    private final Duration ttl;
    private static final String PATRON = "vehicle:*:last";

    public UltimasPosicionesRedis(
            ReactiveStringRedisTemplate redis, TelemetriaProperties properties) {
        this.redis = redis;
        this.ttl = properties.ttlUltimaPosicion();
    }

    /*
    2 · clave
    Firma     static String clave(UUID vehicleId)
    Devuelve  "vehicle:" + vehicleId + ":last".
    */

    static String clave(UUID vehicleId) {
        return "vehicle:" + vehicleId + ":last";
    }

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
    @Override
    public Flux<UltimaPosicion> todas() {
        return redis.scan(ScanOptions.scanOptions().match(PATRON).count(500).build())
                .flatMap(
                        clave ->
                                redis.opsForHash()
                                        .entries(clave)
                                        .collectMap(Map.Entry::getKey, Map.Entry::getValue)
                                        .filter(campos -> !campos.isEmpty())
                                        .map(
                                                campos ->
                                                        desdeCampos(
                                                                UUID.fromString(
                                                                        clave.substring(
                                                                                8,
                                                                                clave.length()
                                                                                        - 5)),
                                                                campos)));
    }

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
    @Override
    public Mono<Void> guardarTodas(List<UltimaPosicion> posiciones) {
        return Flux.fromIterable(posiciones)
                .flatMap(
                        posicion ->
                                redis.opsForHash()
                                        .putAll(clave(posicion.vehicleId()), aCampos(posicion))
                                        .then(redis.expire(clave(posicion.vehicleId()), ttl)))
                .then();
    }

    /*
    5 · aCampos y desdeCampos
    Firma     static Map<String, String> aCampos(UltimaPosicion posicion)
              static UltimaPosicion desdeCampos(UUID vehicleId, Map<Object, Object> campos)
    Hace      aCampos: ts con toString(), lat y lon con toPlainString(); speedKmh y headingDeg solo
              si no son nulos. desdeCampos: lo inverso, con OffsetDateTime.parse y new BigDecimal.
    */

    static Map<String, String> aCampos(UltimaPosicion posicion) {
        var campos = new HashMap<String, String>();
        campos.put("ts", posicion.ts().toString());
        campos.put("lat", posicion.lat().toPlainString());
        campos.put("lon", posicion.lon().toPlainString());
        if (posicion.speedKmh() != null) {
            campos.put("speedKmh", posicion.speedKmh().toPlainString());
        }
        if (posicion.headingDeg() != null) {
            campos.put("headingDeg", posicion.headingDeg().toString());
        }
        return campos;
    }

    static UltimaPosicion desdeCampos(UUID vehicleId, Map<Object, Object> campos) {
        var ts = OffsetDateTime.parse((String) campos.get("ts"));
        var lat = new BigDecimal((String) campos.get("lat"));
        var lon = new BigDecimal((String) campos.get("lon"));
        var speedKmh =
                campos.containsKey("speedKmh")
                        ? new BigDecimal((String) campos.get("speedKmh"))
                        : null;
        var headingDeg =
                campos.containsKey("headingDeg")
                        ? Short.valueOf((String) campos.get("headingDeg"))
                        : null;
        return new UltimaPosicion(vehicleId, ts, lat, lon, speedKmh, headingDeg);
    }
}
