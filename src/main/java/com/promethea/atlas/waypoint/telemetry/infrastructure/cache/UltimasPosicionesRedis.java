package com.promethea.atlas.waypoint.telemetry.infrastructure.cache;

import com.promethea.atlas.waypoint.telemetry.application.TelemetriaProperties;
import com.promethea.atlas.waypoint.telemetry.application.UltimaPosicion;
import com.promethea.atlas.waypoint.telemetry.application.UltimasPosiciones;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class UltimasPosicionesRedis implements UltimasPosiciones {

    private static final Logger log = LoggerFactory.getLogger(UltimasPosicionesRedis.class);
    private static final String PATRON = "vehicle:*:last";

    private final ReactiveStringRedisTemplate redis;
    private final Duration ttl;
    private final Counter errores;

    public UltimasPosicionesRedis(
            ReactiveStringRedisTemplate redis,
            TelemetriaProperties properties,
            MeterRegistry metricas) {
        this.redis = redis;
        this.ttl = properties.ttlUltimaPosicion();
        this.errores = metricas.counter("telemetria.redis.errores");
    }

    static String clave(UUID vehicleId) {
        return "vehicle:" + vehicleId + ":last";
    }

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

    @Override
    public Mono<Void> guardarTodas(List<UltimaPosicion> posiciones) {
        return Flux.fromIterable(posiciones).concatMap(this::guardarSiEsMasNueva).then();
    }

    private static final String LUA =
            """
            local actual = redis.call('HGET', KEYS[1], 'epochMs')
            if actual and tonumber(actual) >= tonumber(ARGV[1]) then return 0 end
            redis.call('DEL', KEYS[1])
            redis.call('HSET', KEYS[1], unpack(ARGV, 3))
            redis.call('PEXPIRE', KEYS[1], ARGV[2])
            return 1
            """;

    static final RedisScript<Long> SI_ES_MAS_NUEVA = RedisScript.of(LUA, Long.class);

    @Override
    public Mono<Boolean> guardarSiEsMasNueva(UltimaPosicion posicion) {
        Map<String, String> campos = aCampos(posicion);
        var args = new ArrayList<String>();
        args.add(campos.get("epochMs"));
        args.add(String.valueOf(ttl.toMillis()));
        campos.forEach(
                (campo, valor) -> {
                    args.add(campo);
                    args.add(valor);
                });
        return redis.execute(SI_ES_MAS_NUEVA, List.of(clave(posicion.vehicleId())), args)
                .next()
                .map(resultado -> resultado == 1L)
                .onErrorResume(
                        error -> {
                            log.warn(
                                    "Redis falló al guardar la posición de {}",
                                    posicion.vehicleId(),
                                    error);
                            errores.increment();
                            return Mono.just(true);
                        });
    }

    static Map<String, String> aCampos(UltimaPosicion posicion) {
        var campos = new HashMap<String, String>();
        campos.put("ts", posicion.ts().toString());
        campos.put("epochMs", String.valueOf(posicion.ts().toInstant().toEpochMilli()));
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
