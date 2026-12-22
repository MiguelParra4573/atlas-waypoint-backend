package com.promethea.atlas.waypoint.common.ratelimit;

import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Contador de ventana fija en Redis. Un script Lua hace {@code INCR} y, en el primer golpe, {@code
 * PEXPIRE} en un solo paso: si el proceso muriera entre los dos comandos, la clave quedaría sin
 * vencer para siempre. Devuelve el conteo y el tiempo que falta para que la ventana cierre.
 */
@Component
public class LimitadorDeTasa {

    private static final Logger log = LoggerFactory.getLogger(LimitadorDeTasa.class);
    private static final String PREFIJO = "ratelimit:";

    private static final String LUA =
            """
            local c = redis.call('INCR', KEYS[1])
            if c == 1 then redis.call('PEXPIRE', KEYS[1], ARGV[1]) end
            local t = redis.call('PTTL', KEYS[1])
            if t < 0 then
              redis.call('PEXPIRE', KEYS[1], ARGV[1])
              t = tonumber(ARGV[1])
            end
            return {c, t}
            """;

    @SuppressWarnings("rawtypes")
    private static final RedisScript<List> CONTAR = RedisScript.of(LUA, List.class);

    private final ReactiveStringRedisTemplate redis;
    private final RateLimitProperties propiedades;

    public LimitadorDeTasa(ReactiveStringRedisTemplate redis, RateLimitProperties propiedades) {
        this.redis = redis;
        this.propiedades = propiedades;
    }

    /**
     * Cuenta un golpe sobre {@code clave} y falla con {@link RateLimitedException} si pasa de
     * {@code tope} en la ventana. Si el límite está apagado o Redis no responde, deja pasar.
     */
    public Mono<Void> exigir(String clave, int tope) {
        if (!propiedades.activo()) {
            return Mono.empty();
        }
        long ventanaMs = propiedades.ventana().toMillis();
        return redis.execute(CONTAR, List.of(PREFIJO + clave), List.of(String.valueOf(ventanaMs)))
                .next()
                .flatMap(resultado -> evaluar(resultado, tope))
                .onErrorResume(
                        error -> {
                            if (error instanceof RateLimitedException limitado) {
                                return Mono.error(limitado);
                            }
                            log.warn("Redis falló al limitar '{}': se deja pasar", clave, error);
                            return Mono.empty();
                        });
    }

    private static Mono<Void> evaluar(List<?> resultado, int tope) {
        long conteo = ((Number) resultado.get(0)).longValue();
        long restanteMs = ((Number) resultado.get(1)).longValue();
        if (conteo <= tope) {
            return Mono.empty();
        }
        long segundos = Math.max(1, (restanteMs + 999) / 1000);
        return Mono.error(new RateLimitedException(Duration.ofSeconds(segundos)));
    }
}
