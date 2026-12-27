package com.promethea.atlas.waypoint.alert.infrastructure.cache;

import com.promethea.atlas.waypoint.alert.application.AlertasProperties;
import com.promethea.atlas.waypoint.alert.application.EstadoDeVentanas;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Adaptador de {@link EstadoDeVentanas} sobre Redis: el contador de {@code SPEEDING} y la marca de
 * inicio de {@code LONG_STOP} viven aquí y no en memoria, así un reinicio del servicio no los
 * pierde. Una clave por vehículo y por tipo: {@code alert:speeding:{id}} y {@code alert:stop:{id}}.
 *
 * <p>Las claves caducan tras {@code waypoint.alertas.ttl-ventanas} sin lecturas. El plazo es
 * deslizante: cada lectura que toca la clave lo renueva, así una parada larga conserva su inicio y
 * solo se pierde la ventana de un vehículo que dejó de emitir. Un script Lua escribe y pone el
 * vencimiento en un solo paso: si el proceso muriera entre los dos comandos, la clave quedaría sin
 * vencer para siempre.
 *
 * <p>Sin decidir G-WPT-046: si Redis no responde, el error sale tal cual y la regla no cuenta.
 */
@Component
public class EstadoDeVentanasRedis implements EstadoDeVentanas {

    private static final RedisScript<Long> SUMAR =
            RedisScript.of(
                    """
                    local c = redis.call('INCR', KEYS[1])
                    redis.call('PEXPIRE', KEYS[1], ARGV[1])
                    return c
                    """,
                    Long.class);

    private static final RedisScript<String> MARCAR =
            RedisScript.of(
                    """
                    redis.call('SETNX', KEYS[1], ARGV[2])
                    redis.call('PEXPIRE', KEYS[1], ARGV[1])
                    return redis.call('GET', KEYS[1])
                    """,
                    String.class);

    private final ReactiveStringRedisTemplate redis;
    private final String ttlMs;

    public EstadoDeVentanasRedis(ReactiveStringRedisTemplate redis, AlertasProperties propiedades) {
        this.redis = redis;
        this.ttlMs = String.valueOf(propiedades.ttlVentanas().toMillis());
    }

    static String claveDeExceso(UUID vehicleId) {
        return "alert:speeding:" + vehicleId;
    }

    static String claveDeParada(UUID vehicleId) {
        return "alert:stop:" + vehicleId;
    }

    @Override
    public Mono<Long> sumarExceso(UUID vehicleId) {
        return redis.execute(SUMAR, List.of(claveDeExceso(vehicleId)), List.of(ttlMs)).next();
    }

    @Override
    public Mono<OffsetDateTime> inicioDeParada(UUID vehicleId, OffsetDateTime ahora) {
        return redis.execute(
                        MARCAR, List.of(claveDeParada(vehicleId)), List.of(ttlMs, ahora.toString()))
                .next()
                .map(OffsetDateTime::parse);
    }

    @Override
    public Mono<Void> reiniciar(UUID vehicleId, AlertType type) {
        return switch (type) {
            case SPEEDING -> redis.delete(claveDeExceso(vehicleId)).then();
            case LONG_STOP -> redis.delete(claveDeParada(vehicleId)).then();
            case GEOFENCE_EXIT, NO_SIGNAL, DELIVERY_DELAYED, PICO_Y_PLACA, ZONE_ENTRY, OFF_HOURS ->
                    Mono.empty();
        };
    }
}
