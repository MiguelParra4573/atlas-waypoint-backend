package com.promethea.atlas.waypoint.alert.infrastructure.cache;

import com.promethea.atlas.waypoint.alert.application.AlertasProperties;
import com.promethea.atlas.waypoint.alert.application.EstadoDeMovimiento;
import com.promethea.atlas.waypoint.alert.application.OffHoursRule;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Adaptador de {@link EstadoDeMovimiento} sobre Redis: {@code alert:offhours:{vehículo}:{regla}}
 * guarda en milisegundos el último movimiento. Como en {@link EstadoDeVentanasRedis}, un script Lua
 * escribe y pone el vencimiento en un solo paso, y el plazo es deslizante. Dura al menos el doble
 * de lo que hay que estar quieto para cerrar: si venciera antes, la alerta no cerraría nunca.
 */
@Component
public class EstadoDeMovimientoRedis implements EstadoDeMovimiento {

    private static final RedisScript<Long> ANOTAR =
            RedisScript.of(
                    """
                    local v = redis.call('GET', KEYS[1])
                    if (not v) or tonumber(v) < tonumber(ARGV[2]) then
                      redis.call('SET', KEYS[1], ARGV[2])
                    end
                    redis.call('PEXPIRE', KEYS[1], ARGV[1])
                    return 1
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

    public EstadoDeMovimientoRedis(
            ReactiveStringRedisTemplate redis, AlertasProperties propiedades) {
        this.redis = redis;
        Duration minimo = OffHoursRule.QUIETO_PARA_CERRAR.multipliedBy(2);
        Duration ttl = propiedades.ttlVentanas();
        this.ttlMs = String.valueOf((ttl.compareTo(minimo) > 0 ? ttl : minimo).toMillis());
    }

    static String clave(UUID vehicleId, UUID ruleId) {
        return "alert:offhours:" + vehicleId + ":" + ruleId;
    }

    @Override
    public Mono<Void> movimiento(UUID vehicleId, UUID ruleId, Instant momento) {
        return redis.execute(
                        ANOTAR,
                        List.of(clave(vehicleId, ruleId)),
                        List.of(ttlMs, String.valueOf(momento.toEpochMilli())))
                .then();
    }

    @Override
    public Mono<Instant> quietoDesde(UUID vehicleId, UUID ruleId, Instant ahora) {
        return redis.execute(
                        MARCAR,
                        List.of(clave(vehicleId, ruleId)),
                        List.of(ttlMs, String.valueOf(ahora.toEpochMilli())))
                .next()
                .map(EstadoDeMovimientoRedis::instante);
    }

    @Override
    public Mono<Instant> ultimoMovimiento(UUID vehicleId, UUID ruleId) {
        return redis.opsForValue()
                .get(clave(vehicleId, ruleId))
                .map(EstadoDeMovimientoRedis::instante);
    }

    private static Instant instante(String milisegundos) {
        return Instant.ofEpochMilli(Long.parseLong(milisegundos));
    }
}
