package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.fleet.domain.Polygon;
import com.promethea.atlas.waypoint.fleet.domain.Vertex;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Caso de uso de fleet para P14: dónde está un punto respecto de las geocercas de un vehículo.
 * Reusa {@code Polygon.contiene}, el ray casting de P03. Lo usa el adaptador de alert.
 *
 * <p>Las geocercas activas quedan en una caché corta en memoria, con el polígono ya leído: se
 * pregunta varias veces por lectura y el motor no debe consultar Postgres en cada una (R6 de P14).
 * {@link GeofenceService} la invalida al guardar; si la base no responde al releer, se sigue con la
 * última.
 */
@Service
public class ZonasDeVehiculos {

    static final Duration VIGENCIA = Duration.ofSeconds(10);

    private static final Logger LOG = LoggerFactory.getLogger(ZonasDeVehiculos.class);

    /**
     * Donde se superponen varias manda el límite más bajo; a igual límite, el nombre decide. Las
     * que no tienen límite van al final.
     */
    private static final Comparator<Zona> POR_LIMITE =
            Comparator.comparingInt(
                            (Zona z) -> z.limiteKmh() == null ? Integer.MAX_VALUE : z.limiteKmh())
                    .thenComparing(Zona::nombre);

    private record Zona(
            String nombre,
            @Nullable Integer limiteKmh,
            boolean deToda,
            Set<UUID> vehiculos,
            Polygon poligono) {

        boolean vigilaA(UUID vehicleId) {
            return deToda || vehiculos.contains(vehicleId);
        }
    }

    private record Cache(List<Zona> zonas, Instant cargadaEn) {}

    private final GeocercasVigentesStore geocercas;
    private final PolygonFormat formato;
    private final Clock reloj;
    private final AtomicReference<@Nullable Cache> cache = new AtomicReference<>();

    public ZonasDeVehiculos(GeocercasVigentesStore geocercas, PolygonFormat formato, Clock reloj) {
        this.geocercas = geocercas;
        this.formato = formato;
        this.reloj = reloj;
    }

    /**
     * Sin geocercas vigentes: {@code (false, false, null, null)}. Con ellas, dentro si alguna
     * contiene el punto; si son varias, con el límite y el nombre de la de límite más bajo. Fuera
     * de todas, el nombre solo va si hay una única: con varias no se sabe de cuál salió.
     */
    public Mono<SituacionEnZonas> situacion(UUID vehicleId, double lat, double lon) {
        return zonas().map(
                        todas ->
                                situacionEn(
                                        todas.stream().filter(z -> z.vigilaA(vehicleId)).toList(),
                                        new Vertex(lat, lon)));
    }

    /** Descarta la caché: la siguiente lectura va a la base. */
    public void invalidar() {
        cache.set(null);
    }

    private Mono<List<Zona>> zonas() {
        return Mono.defer(
                () -> {
                    Cache actual = cache.get();
                    Instant ahora = reloj.instant();
                    if (actual != null && ahora.isBefore(actual.cargadaEn().plus(VIGENCIA))) {
                        return Mono.just(actual.zonas());
                    }
                    Mono<List<Zona>> leidas =
                            geocercas
                                    .vigentes()
                                    .map(this::zona)
                                    .sort(POR_LIMITE)
                                    .collectList()
                                    .doOnNext(zonas -> cache.set(new Cache(zonas, ahora)));
                    return actual == null
                            ? leidas
                            : leidas.onErrorResume(
                                    error -> {
                                        LOG.warn(
                                                "No se pudieron leer las geocercas; se usa la"
                                                        + " última caché",
                                                error);
                                        return Mono.just(actual.zonas());
                                    });
                });
    }

    private Zona zona(GeocercaVigente vigente) {
        var geocerca = vigente.geocerca();
        return new Zona(
                geocerca.name(),
                geocerca.speedLimitKmh(),
                geocerca.fleetWide(),
                vigente.vehiculos(),
                formato.leer(geocerca.polygon()));
    }

    /** {@code vigentes} viene en el orden de {@link #POR_LIMITE}: la primera que contiene manda. */
    private static SituacionEnZonas situacionEn(List<Zona> vigentes, Vertex punto) {
        if (vigentes.isEmpty()) {
            return new SituacionEnZonas(false, false, null, null);
        }
        String unica = vigentes.size() == 1 ? vigentes.get(0).nombre() : null;
        return vigentes.stream()
                .filter(zona -> zona.poligono().contiene(punto))
                .findFirst()
                .map(zona -> new SituacionEnZonas(true, true, zona.limiteKmh(), zona.nombre()))
                .orElseGet(() -> new SituacionEnZonas(true, false, null, unica));
    }
}
