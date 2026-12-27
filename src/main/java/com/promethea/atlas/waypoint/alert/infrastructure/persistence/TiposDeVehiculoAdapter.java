package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import com.promethea.atlas.waypoint.alert.application.DatosDeVehiculos;
import com.promethea.atlas.waypoint.alert.application.TiposDeVehiculo;
import com.promethea.atlas.waypoint.alert.application.VehiculoVigilado;
import com.promethea.atlas.waypoint.fleet.application.ConsultaDeTiposDeVehiculo;
import com.promethea.atlas.waypoint.fleet.application.ConsultaDeVehiculos;
import com.promethea.atlas.waypoint.fleet.application.VehiculoDeFlota;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Adaptador de {@link TiposDeVehiculo} y {@link DatosDeVehiculos} sobre fleet. Cada vehículo se
 * recuerda unos segundos, en una sola caché para los dos puertos, para no consultar la base por
 * cada posición; si la base falla, vale el último leído.
 */
@Component
public class TiposDeVehiculoAdapter implements TiposDeVehiculo, DatosDeVehiculos {

    static final Duration VIGENCIA = Duration.ofSeconds(10);

    private static final Logger LOG = LoggerFactory.getLogger(TiposDeVehiculoAdapter.class);

    private record Leido(VehiculoDeFlota vehiculo, Instant leidoEn) {}

    private final ConsultaDeVehiculos vehiculos;
    private final ConsultaDeTiposDeVehiculo tipos;
    private final Clock reloj;
    private final Map<UUID, Leido> cache = new ConcurrentHashMap<>();

    public TiposDeVehiculoAdapter(
            ConsultaDeVehiculos vehiculos, ConsultaDeTiposDeVehiculo tipos, Clock reloj) {
        this.vehiculos = vehiculos;
        this.tipos = tipos;
        this.reloj = reloj;
    }

    @Override
    public Mono<String> delVehiculo(UUID vehicleId) {
        return leer(vehicleId).map(VehiculoDeFlota::type);
    }

    @Override
    public Mono<Boolean> existe(String codigo) {
        return tipos.existe(codigo);
    }

    @Override
    public Mono<VehiculoVigilado> vehiculo(UUID vehicleId, LocalDate fecha) {
        return leer(vehicleId).map(v -> vigilado(v, fecha));
    }

    @Override
    public Flux<VehiculoVigilado> operativos(LocalDate fecha) {
        return vehiculos.operativos().map(v -> vigilado(v, fecha));
    }

    @Override
    public Mono<Boolean> bloquearOperativo(UUID vehicleId) {
        return vehiculos.bloquearOperativo(vehicleId);
    }

    private Mono<VehiculoDeFlota> leer(UUID vehicleId) {
        return Mono.defer(
                () -> {
                    Leido anterior = cache.get(vehicleId);
                    Instant ahora = reloj.instant();
                    if (anterior != null && ahora.isBefore(anterior.leidoEn().plus(VIGENCIA))) {
                        return Mono.just(anterior.vehiculo());
                    }
                    Mono<VehiculoDeFlota> leido =
                            vehiculos
                                    .porId(vehicleId)
                                    .doOnNext(v -> cache.put(vehicleId, new Leido(v, ahora)));
                    if (anterior == null) {
                        return leido;
                    }
                    return leido.onErrorResume(
                            error -> {
                                LOG.warn("No se pudo releer el vehículo", error);
                                return Mono.just(anterior.vehiculo());
                            });
                });
    }

    private static VehiculoVigilado vigilado(VehiculoDeFlota v, LocalDate fecha) {
        return new VehiculoVigilado(v.id(), v.plate(), v.type(), v.operativo(), v.exentoEn(fecha));
    }
}
