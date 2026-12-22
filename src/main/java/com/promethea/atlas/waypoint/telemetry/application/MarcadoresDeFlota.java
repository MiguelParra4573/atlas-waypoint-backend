package com.promethea.atlas.waypoint.telemetry.application;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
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

    public MarcadoresDeFlota(SnapshotDeFlota snapshot, IdentidadesDeVehiculos identidades) {
        this.snapshot = snapshot;
        this.identidades = identidades;
    }

    public Mono<List<MarcadorDeFlota>> marcadores() {
        return Mono.zip(
                        snapshot.snapshot(),
                        identidades.todas().collectMap(IdentidadDeVehiculo::vehicleId))
                .map(par -> unir(par.getT1(), par.getT2()));
    }

    private static List<MarcadorDeFlota> unir(
            List<UltimaPosicion> posiciones, Map<UUID, IdentidadDeVehiculo> porId) {
        return posiciones.stream()
                .map(
                        p -> {
                            IdentidadDeVehiculo identidad = porId.get(p.vehicleId());
                            return identidad == null
                                    ? new MarcadorDeFlota(p, null, null)
                                    : new MarcadorDeFlota(p, identidad.plate(), identidad.status());
                        })
                .toList();
    }
}
