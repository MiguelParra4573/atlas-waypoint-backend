package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import com.promethea.atlas.waypoint.alert.application.ZonasDeReglas;
import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import com.promethea.atlas.waypoint.fleet.application.Perimetro;
import com.promethea.atlas.waypoint.fleet.application.PuntoEnGeocerca;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Adaptador de {@link ZonasDeReglas} sobre fleet, con el mismo recuerdo de unos segundos que los
 * vehículos: una zona editada o desactivada surte efecto al vencer, y si la base falla vale la
 * última leída.
 */
@Component
public class ZonasDeReglasAdapter implements ZonasDeReglas {

    static final Duration VIGENCIA = Duration.ofSeconds(10);

    private static final Logger LOG = LoggerFactory.getLogger(ZonasDeReglasAdapter.class);

    private record Leida(Optional<Perimetro> perimetro, Instant leidaEn) {}

    private final PuntoEnGeocerca geocercas;
    private final Clock reloj;
    private final Map<UUID, Leida> cache = new ConcurrentHashMap<>();

    public ZonasDeReglasAdapter(PuntoEnGeocerca geocercas, Clock reloj) {
        this.geocercas = geocercas;
        this.reloj = reloj;
    }

    @Override
    public Mono<Boolean> contiene(UUID geofenceId, PuntoGeo punto) {
        return leer(geofenceId)
                .map(zona -> zona.map(p -> p.contiene(punto.lat(), punto.lon())).orElse(false));
    }

    @Override
    public Mono<String> nombre(UUID geofenceId) {
        return leer(geofenceId).flatMap(zona -> Mono.justOrEmpty(zona.map(Perimetro::nombre)));
    }

    private Mono<Optional<Perimetro>> leer(UUID geofenceId) {
        return Mono.defer(
                () -> {
                    Leida anterior = cache.get(geofenceId);
                    Instant ahora = reloj.instant();
                    if (anterior != null && ahora.isBefore(anterior.leidaEn().plus(VIGENCIA))) {
                        return Mono.just(anterior.perimetro());
                    }
                    Mono<Optional<Perimetro>> leida =
                            geocercas
                                    .perimetro(geofenceId)
                                    .map(Optional::of)
                                    .defaultIfEmpty(Optional.empty())
                                    .doOnNext(p -> cache.put(geofenceId, new Leida(p, ahora)));
                    if (anterior == null) {
                        return leida;
                    }
                    return leida.onErrorResume(
                            error -> {
                                LOG.warn("No se pudo releer la zona de una regla", error);
                                return Mono.just(anterior.perimetro());
                            });
                });
    }
}
