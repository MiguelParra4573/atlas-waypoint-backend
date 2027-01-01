package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.alert.application.LimiteEnPunto;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * El snapshot que pinta el mapa: cada última posición con la placa y el estado del vehículo, en una
 * sola respuesta. Así el frontend no necesita leer el catálogo de flota, que exige {@code
 * GESTIONAR_FLOTA}.
 */
@Service
public class MarcadoresDeFlota {

    private final SnapshotDeFlota snapshot;
    private final IdentidadesDeVehiculos identidades;
    private final LimitesDePosiciones limites;

    public MarcadoresDeFlota(
            SnapshotDeFlota snapshot,
            IdentidadesDeVehiculos identidades,
            LimitesDePosiciones limites) {
        this.snapshot = snapshot;
        this.identidades = identidades;
        this.limites = limites;
    }

    public Mono<List<MarcadorDeFlota>> marcadores() {
        return Mono.zip(
                        snapshot.snapshot(),
                        identidades.todas().collectMap(IdentidadDeVehiculo::vehicleId))
                .flatMap(par -> unir(par.getT1(), par.getT2()));
    }

    private Mono<List<MarcadorDeFlota>> unir(
            List<UltimaPosicion> posiciones, Map<UUID, IdentidadDeVehiculo> porId) {
        return Flux.fromIterable(posiciones)
                .concatMap(
                        p ->
                                limites.de(p.vehicleId(), p.lat(), p.lon())
                                        .map(limite -> marcador(p, porId, limite)))
                .collectList();
    }

    private static MarcadorDeFlota marcador(
            UltimaPosicion p, Map<UUID, IdentidadDeVehiculo> porId, LimiteEnPunto limite) {
        IdentidadDeVehiculo identidad = porId.get(p.vehicleId());
        return identidad == null
                ? new MarcadorDeFlota(p, null, null, limite)
                : new MarcadorDeFlota(p, identidad.plate(), identidad.status(), limite);
    }
}
