package com.promethea.atlas.waypoint.alert.infrastructure.cache;

import com.promethea.atlas.waypoint.alert.application.EstadoDeVentanas;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Adaptador de {@link EstadoDeVentanas} sobre Redis: el contador de {@code SPEEDING} y la marca de
 * inicio de {@code LONG_STOP} viven aquí y no en memoria, así un reinicio del servicio no los
 * pierde. Una clave por vehículo y por tipo: {@code alert:speeding:{id}} y {@code alert:stop:{id}}.
 *
 * <p>Sin decidir G-WPT-046: si Redis no responde, el error sale tal cual y la regla no cuenta.
 * Tampoco está decidido cuánto vive una clave sin lecturas: hoy no expira.
 */
@Component
public class EstadoDeVentanasRedis implements EstadoDeVentanas {

    private final ReactiveStringRedisTemplate redis;

    public EstadoDeVentanasRedis(ReactiveStringRedisTemplate redis) {
        this.redis = redis;
    }

    static String claveDeExceso(UUID vehicleId) {
        return "alert:speeding:" + vehicleId;
    }

    static String claveDeParada(UUID vehicleId) {
        return "alert:stop:" + vehicleId;
    }

    @Override
    public Mono<Long> sumarExceso(UUID vehicleId) {
        return redis.opsForValue().increment(claveDeExceso(vehicleId));
    }

    @Override
    public Mono<OffsetDateTime> inicioDeParada(UUID vehicleId, OffsetDateTime ahora) {
        String clave = claveDeParada(vehicleId);
        return redis.opsForValue()
                .setIfAbsent(clave, ahora.toString())
                .then(redis.opsForValue().get(clave))
                .map(OffsetDateTime::parse);
    }

    @Override
    public Mono<Void> reiniciar(UUID vehicleId, AlertType type) {
        return switch (type) {
            case SPEEDING -> redis.delete(claveDeExceso(vehicleId)).then();
            case LONG_STOP -> redis.delete(claveDeParada(vehicleId)).then();
            case GEOFENCE_EXIT, NO_SIGNAL, DELIVERY_DELAYED -> Mono.empty();
        };
    }
}
