package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.fleet.domain.DuplicateGeofenceNameException;
import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import com.promethea.atlas.waypoint.fleet.domain.GeofenceNotFoundException;
import com.promethea.atlas.waypoint.fleet.domain.GeofencePurpose;
import com.promethea.atlas.waypoint.fleet.domain.Polygon;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import com.promethea.atlas.waypoint.fleet.domain.VehicleNotFoundException;
import com.promethea.atlas.waypoint.fleet.domain.Vertex;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class GeofenceService {

    private final GeofenceStore geocercas;
    private final VehicleStore vehiculos;
    private final PolygonFormat formato;
    private final ZonasDeVehiculos zonas;

    public GeofenceService(
            GeofenceStore geocercas,
            VehicleStore vehiculos,
            PolygonFormat formato,
            ZonasDeVehiculos zonas) {
        this.geocercas = geocercas;
        this.vehiculos = vehiculos;
        this.formato = formato;
        this.zonas = zonas;
    }

    public Mono<Geofence> crear(
            String name,
            List<Vertex> vertices,
            @Nullable Integer speedLimitKmh,
            boolean fleetWide) {
        return crear(name, vertices, speedLimitKmh, fleetWide, null);
    }

    /** Un {@code purpose} nulo crea la geocerca como {@code OTHER}. */
    public Mono<Geofence> crear(
            String name,
            List<Vertex> vertices,
            @Nullable Integer speedLimitKmh,
            boolean fleetWide,
            @Nullable GeofencePurpose purpose) {
        return Mono.fromCallable(() -> escribirSinCruces(vertices))
                .flatMap(
                        polygon ->
                                geocercas
                                        .existeNombre(name)
                                        .flatMap(
                                                exists -> {
                                                    if (exists) {
                                                        return Mono.error(
                                                                () ->
                                                                        new DuplicateGeofenceNameException(
                                                                                name));
                                                    }
                                                    Geofence geofence =
                                                            Geofence.nueva(
                                                                    name,
                                                                    polygon,
                                                                    speedLimitKmh,
                                                                    fleetWide);
                                                    return guardar(
                                                            purpose == null
                                                                    ? geofence
                                                                    : geofence.conProposito(
                                                                            purpose));
                                                }));
    }

    public Mono<Geofence> editar(UUID id, List<Vertex> vertices, @Nullable Integer speedLimitKmh) {
        return editar(id, null, vertices, speedLimitKmh, null);
    }

    public Mono<Geofence> editar(
            UUID id,
            @Nullable String name,
            List<Vertex> vertices,
            @Nullable Integer speedLimitKmh,
            @Nullable Boolean fleetWide) {
        return editar(id, name, vertices, speedLimitKmh, fleetWide, null);
    }

    /**
     * Edita polígono y límite y, si vienen, el nombre (422 si es el de otra geocerca), el alcance
     * global y el propósito. Un {@code name}, {@code fleetWide} o {@code purpose} nulo conserva el
     * valor actual.
     */
    public Mono<Geofence> editar(
            UUID id,
            @Nullable String name,
            List<Vertex> vertices,
            @Nullable Integer speedLimitKmh,
            @Nullable Boolean fleetWide,
            @Nullable GeofencePurpose purpose) {
        return buscar(id)
                .flatMap(
                        existente ->
                                Mono.fromCallable(() -> escribirSinCruces(vertices))
                                        .flatMap(
                                                polygon -> {
                                                    Geofence editada =
                                                            existente.editada(
                                                                    polygon, speedLimitKmh);
                                                    if (fleetWide != null) {
                                                        editada = editada.conAlcance(fleetWide);
                                                    }
                                                    if (purpose != null) {
                                                        editada = editada.conProposito(purpose);
                                                    }
                                                    return conNombre(editada, name);
                                                }))
                .flatMap(this::guardar);
    }

    /** Guarda y descarta la caché de {@link ZonasDeVehiculos}: el cambio rige desde ya. */
    private Mono<Geofence> guardar(Geofence geocerca) {
        return geocercas.guardar(geocerca).doOnSuccess(guardada -> zonas.invalidar());
    }

    private Mono<Geofence> conNombre(Geofence geocerca, @Nullable String name) {
        if (name == null || name.equals(geocerca.name())) {
            return Mono.just(geocerca);
        }
        return geocercas
                .existeNombreDeOtra(name, Objects.requireNonNull(geocerca.id()))
                .flatMap(
                        repetido ->
                                repetido
                                        ? Mono.<Geofence>error(
                                                () -> new DuplicateGeofenceNameException(name))
                                        : Mono.just(geocerca.renombrada(name)));
    }

    private String escribirSinCruces(List<Vertex> vertices) {
        Polygon poligono = new Polygon(vertices);
        poligono.exigirSinCruces();
        return formato.escribir(poligono);
    }

    private Mono<Geofence> buscar(UUID id) {
        return geocercas
                .buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new GeofenceNotFoundException(id)));
    }

    /** Idempotente: reactivar una geocerca ya activa la devuelve igual. */
    public Mono<Geofence> reactivar(UUID id) {
        return buscar(id)
                .flatMap(
                        geocerca ->
                                geocerca.active()
                                        ? Mono.just(geocerca)
                                        : guardar(geocerca.conActividad(true)));
    }

    /** Idempotente: quitar una geocerca que el vehículo no tenía no falla. 404 si no existen. */
    public Mono<Void> desasignar(UUID vehicleId, UUID geofenceId) {
        return vehiculos
                .buscarPorId(vehicleId)
                .switchIfEmpty(Mono.error(() -> new VehicleNotFoundException(vehicleId)))
                .then(Mono.defer(() -> buscar(geofenceId)))
                .then(
                        Mono.defer(
                                () ->
                                        geocercas
                                                .desasignar(vehicleId, geofenceId)
                                                .doOnSuccess(v -> zonas.invalidar())));
    }

    /** Vehículos con la geocerca asignada, por placa. Las globales no listan a nadie. */
    public Mono<PagedResult<Vehicle>> vehiculosAsignados(UUID geofenceId, PageParams pagina) {
        return buscar(geofenceId)
                .then(
                        Mono.zip(
                                vehiculos
                                        .listarAsignadosAGeocerca(geofenceId, pagina)
                                        .collectList(),
                                vehiculos.contarAsignadosAGeocerca(geofenceId),
                                (lista, total) ->
                                        new PagedResult<>(
                                                lista, pagina.page(), pagina.size(), total)));
    }

    public Mono<Geofence> desactivar(UUID id) {
        return geocercas
                .buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new GeofenceNotFoundException(id)))
                .flatMap(
                        existingGeofence -> {
                            if (!existingGeofence.active()) {
                                return Mono.just(existingGeofence);
                            }
                            Geofence deactivatedGeofence = existingGeofence.conActividad(false);
                            return guardar(deactivatedGeofence);
                        });
    }

    public Mono<Void> asignar(UUID vehicleId, UUID geofenceId) {
        return vehiculos
                .buscarPorId(vehicleId)
                .switchIfEmpty(Mono.error(() -> new VehicleNotFoundException(vehicleId)))
                .then(
                        geocercas
                                .buscarPorId(geofenceId)
                                .switchIfEmpty(
                                        Mono.error(() -> new GeofenceNotFoundException(geofenceId)))
                                .flatMap(
                                        geofence ->
                                                geocercas
                                                        .asignar(vehicleId, geofenceId)
                                                        .doOnSuccess(v -> zonas.invalidar())));
    }

    /** Por nombre, activas o no; {@code purpose} nulo no filtra. */
    public Mono<PagedResult<Geofence>> listar(
            PageParams pagina, @Nullable GeofencePurpose purpose) {
        return Mono.zip(
                geocercas.listar(pagina, purpose).collectList(),
                geocercas.contar(purpose),
                (geofences, total) ->
                        new PagedResult<>(geofences, pagina.page(), pagina.size(), total));
    }

    public Polygon poligono(Geofence geocerca) {
        return formato.leer(geocerca.polygon());
    }
}
