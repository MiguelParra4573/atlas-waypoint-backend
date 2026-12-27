package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import com.promethea.atlas.waypoint.alert.application.TiposDeVehiculo;
import com.promethea.atlas.waypoint.fleet.application.ConsultaDeTiposDeVehiculo;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Adaptador de {@link TiposDeVehiculo} sobre fleet. El tipo de cada vehículo se recuerda unos
 * segundos para no consultar la base por cada posición; si la base falla, vale el último leído.
 */
@Component
public class TiposDeVehiculoAdapter implements TiposDeVehiculo {

    static final Duration VIGENCIA = Duration.ofSeconds(10);

    private static final Logger LOG = LoggerFactory.getLogger(TiposDeVehiculoAdapter.class);

    private record Leido(String codigo, Instant leidoEn) {}

    private final ConsultaDeTiposDeVehiculo consulta;
    private final Clock reloj;
    private final Map<UUID, Leido> cache = new ConcurrentHashMap<>();

    public TiposDeVehiculoAdapter(ConsultaDeTiposDeVehiculo consulta, Clock reloj) {
        this.consulta = consulta;
        this.reloj = reloj;
    }

    @Override
    public Mono<String> delVehiculo(UUID vehicleId) {
        return Mono.defer(
                () -> {
                    Leido anterior = cache.get(vehicleId);
                    Instant ahora = reloj.instant();
                    if (anterior != null && ahora.isBefore(anterior.leidoEn().plus(VIGENCIA))) {
                        return Mono.just(anterior.codigo());
                    }
                    Mono<String> leido =
                            consulta.delVehiculo(vehicleId)
                                    .doOnNext(
                                            codigo ->
                                                    cache.put(vehicleId, new Leido(codigo, ahora)));
                    if (anterior == null) {
                        return leido;
                    }
                    return leido.onErrorResume(
                            error -> {
                                LOG.warn("No se pudo releer el tipo del vehículo", error);
                                return Mono.just(anterior.codigo());
                            });
                });
    }

    @Override
    public Mono<Boolean> existe(String codigo) {
        return consulta.existe(codigo);
    }
}
