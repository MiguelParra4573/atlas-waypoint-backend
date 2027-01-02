package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.common.FiltroInvalidoException;
import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.common.validacion.Placas;
import com.promethea.atlas.waypoint.fleet.domain.DuplicatePlateException;
import com.promethea.atlas.waypoint.fleet.domain.ExencionPicoPlaca;
import com.promethea.atlas.waypoint.fleet.domain.InvalidVehicleTransitionException;
import com.promethea.atlas.waypoint.fleet.domain.InvalidVehicleTypeException;
import com.promethea.atlas.waypoint.fleet.domain.PlateTakenException;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import com.promethea.atlas.waypoint.fleet.domain.VehicleInUseException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleNotFoundException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import com.promethea.atlas.waypoint.fleet.domain.VehicleType;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class VehicleService {

    private final VehicleStore vehicleStore;
    private final OngoingDeliveries ongoingDeliveries;
    private final VehicleTypeStore tipos;
    private final GpsDeviceStore dispositivos;
    private final AlertasDeBaja alertas;
    private final Clock reloj;

    public VehicleService(
            VehicleStore vehicleStore,
            OngoingDeliveries ongoingDeliveries,
            VehicleTypeStore tipos,
            GpsDeviceStore dispositivos,
            AlertasDeBaja alertas,
            Clock reloj) {
        this.vehicleStore = vehicleStore;
        this.ongoingDeliveries = ongoingDeliveries;
        this.tipos = tipos;
        this.dispositivos = dispositivos;
        this.alertas = alertas;
        this.reloj = reloj;
    }

    /** El tipo debe ser un código del catálogo y estar activo (422 en el campo {@code type}). */
    private Mono<Void> validarTipo(String type) {
        return tipos.buscar(type)
                .filter(VehicleType::active)
                .switchIfEmpty(Mono.error(() -> new InvalidVehicleTypeException(type)))
                .then();
    }

    public Mono<Vehicle> crear(String rawPlate, String type, @Nullable Integer capacityKg) {
        return crear(rawPlate, type, capacityKg, null);
    }

    public Mono<Vehicle> crear(
            String rawPlate,
            String type,
            @Nullable Integer capacityKg,
            @Nullable DatosDeExencion exencion) {
        String plate = Placas.normalizar(rawPlate);
        return validarTipo(type)
                .then(Mono.defer(() -> vehicleStore.existePlaca(plate)))
                .flatMap(
                        exists -> {
                            if (exists) {
                                return Mono.error(() -> new DuplicatePlateException(plate));
                            } else {
                                Vehicle vehiculo =
                                        Vehicle.nuevo(plate, type, capacityKg)
                                                .conExencion(aDominio(exencion));
                                return vehicleStore.guardar(vehiculo);
                            }
                        });
    }

    @Transactional
    public Mono<Vehicle> editar(UUID id, String type, @Nullable Integer capacityKg) {
        return editar(id, null, type, capacityKg);
    }

    @Transactional
    public Mono<Vehicle> editar(
            UUID id, @Nullable String plate, String type, @Nullable Integer capacityKg) {
        return editar(id, plate, type, capacityKg, null);
    }

    /**
     * Edita tipo y capacidad y, si viene {@code plate}, también la placa: 409 si es la de otro
     * vehículo. Una placa nula o igual a la actual no consulta ni cambia nada. La exención de pico
     * y placa solo cambia si viene {@code exencion}.
     */
    @Transactional
    public Mono<Vehicle> editar(
            UUID id,
            @Nullable String plate,
            String type,
            @Nullable Integer capacityKg,
            @Nullable CambioDeExencion exencion) {
        return vehicleStore
                .buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new VehicleNotFoundException(id)))
                .flatMap(
                        existente ->
                                // Un tipo ya dado de baja sigue valiendo en el vehículo que lo
                                // tiene.
                                (type.equals(existente.type())
                                                ? Mono.<Void>empty()
                                                : validarTipo(type))
                                        .thenReturn(existente))
                .flatMap(
                        existente -> {
                            Vehicle conDatos = existente.editar(type, capacityKg);
                            Vehicle editado =
                                    exencion == null
                                            ? conDatos
                                            : conDatos.conExencion(aDominio(exencion.nueva()));
                            if (plate == null) {
                                return Mono.just(editado);
                            }
                            String nueva = Placas.normalizar(plate);
                            if (nueva.equals(existente.plate())) {
                                return Mono.just(editado);
                            }
                            return vehicleStore
                                    .existePlacaDeOtro(nueva, id)
                                    .flatMap(
                                            tomada ->
                                                    tomada
                                                            ? Mono.<Vehicle>error(
                                                                    () ->
                                                                            new PlateTakenException(
                                                                                    nueva))
                                                            : Mono.just(editado.conPlaca(nueva)));
                        })
                .flatMap(vehicleStore::guardar);
    }

    private static @Nullable ExencionPicoPlaca aDominio(@Nullable DatosDeExencion datos) {
        return datos == null ? null : datos.aDominio();
    }

    @Transactional
    public Mono<Vehicle> cambiarEstado(UUID id, VehicleStatus destino) {
        return vehicleStore
                .buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new VehicleNotFoundException(id)))
                .flatMap(
                        vehicle -> {
                            if (destino != VehicleStatus.MAINTENANCE
                                    && destino != VehicleStatus.IDLE) {
                                return Mono.error(
                                        () ->
                                                new InvalidVehicleTransitionException(
                                                        vehicle.status(), destino));
                            }
                            if (vehicle.status().exigeSinEntregasEnTransito(destino)) {
                                return ongoingDeliveries
                                        .tieneEntregasEnTransito(id)
                                        .flatMap(
                                                tiene -> {
                                                    if (tiene) {
                                                        return Mono.error(
                                                                () ->
                                                                        new VehicleInUseException(
                                                                                vehicle.plate()));
                                                    } else {
                                                        return Mono.just(vehicle);
                                                    }
                                                });
                            } else {
                                return Mono.just(vehicle);
                            }
                        })
                .map(v -> v.cambiarEstado(destino))
                .flatMap(vehicleStore::guardar);
    }

    /**
     * IDLE a ACTIVE al salir una entrega (G-WPT-016). No toca un vehículo en otro estado ni pisa un
     * cambio concurrente; devuelve si lo cambió.
     */
    public Mono<Boolean> activarSiLibre(UUID id) {
        return vehicleStore.cambiarEstadoSi(id, VehicleStatus.IDLE, VehicleStatus.ACTIVE);
    }

    /** ACTIVE a IDLE al cerrarse su última entrega (G-WPT-016); devuelve si lo cambió. */
    public Mono<Boolean> liberarSiActivo(UUID id) {
        return vehicleStore.cambiarEstadoSi(id, VehicleStatus.ACTIVE, VehicleStatus.IDLE);
    }

    /**
     * Da de baja el vehículo, libera su GPS y cierra sus alertas, todo en una transacción. El
     * vehículo se guarda antes de cerrar las alertas: ese UPDATE es el que frena a quien esté
     * creando una en ese momento.
     */
    @Transactional
    public Mono<Vehicle> retirar(UUID id) {
        return vehicleStore
                .buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new VehicleNotFoundException(id)))
                .flatMap(
                        vehicle ->
                                ongoingDeliveries
                                        .tieneEntregasEnTransito(id)
                                        .flatMap(
                                                tiene -> {
                                                    if (tiene) {
                                                        return Mono.error(
                                                                () ->
                                                                        new VehicleInUseException(
                                                                                vehicle.plate()));
                                                    } else {
                                                        return Mono.just(vehicle);
                                                    }
                                                }))
                .map(Vehicle::retirar)
                .flatMap(vehicleStore::guardar)
                .flatMap(
                        retirado ->
                                dispositivos
                                        .liberarDeVehiculo(id)
                                        .then(Mono.defer(() -> alertas.cerrar(id)))
                                        .thenReturn(retirado));
    }

    public Mono<PagedResult<Vehicle>> listar(PageParams pagina) {
        return listar(null, null, pagina);
    }

    public Mono<PagedResult<Vehicle>> listar(
            @Nullable VehicleStatus status, @Nullable String q, PageParams pagina) {
        return listar(status, q, null, null, pagina);
    }

    /**
     * Listado de gestión. Sin {@code status} son los operativos (sin retirados); con {@code status}
     * solo ese estado, retirados incluidos. {@code q} busca por trozo de placa sin distinguir
     * mayúsculas ni guiones. {@code type} tiene que estar en el catálogo (dado de baja también
     * vale: puede haber vehículos con él) y {@code exento} mira la exención vigente hoy.
     */
    public Mono<PagedResult<Vehicle>> listar(
            @Nullable VehicleStatus status,
            @Nullable String q,
            @Nullable String type,
            @Nullable Boolean exento,
            PageParams pagina) {
        String trozo = q == null ? "" : Placas.normalizar(q).replace("-", "").replace(" ", "");
        FiltroDeVehiculos filtro =
                new FiltroDeVehiculos(
                        status,
                        trozo.isEmpty() ? null : trozo,
                        type,
                        exento,
                        LocalDate.now(reloj.withZone(ExencionPicoPlaca.ZONA)));
        Mono<Void> tipoConocido =
                type == null
                        ? Mono.empty()
                        : tipos.buscar(type)
                                .switchIfEmpty(
                                        Mono.error(
                                                () ->
                                                        new FiltroInvalidoException(
                                                                "type",
                                                                "El tipo de vehículo del filtro no"
                                                                        + " existe.")))
                                .then();
        return tipoConocido.then(
                Mono.defer(
                        () ->
                                Mono.zip(
                                        vehicleStore.listar(filtro, pagina).collectList(),
                                        vehicleStore.contar(filtro),
                                        (lista, total) ->
                                                new PagedResult<>(
                                                        lista,
                                                        pagina.page(),
                                                        pagina.size(),
                                                        total))));
    }

    /** Toda la flota operativa por placa, haya o no reportado posición alguna vez. */
    public Flux<VehiculoElegible> elegibles() {
        return vehicleStore.listarElegibles();
    }

    /** Esos vehículos, dados de baja o no, con quien los conduce ahora. */
    public Flux<VehiculoConConductor> conConductor(Collection<UUID> ids) {
        return vehicleStore.listarConConductor(ids);
    }

    public Mono<VehicleAvailability> disponibilidad(UUID id) {
        return vehicleStore.buscarPorId(id).map(VehicleAvailability::desde);
    }
}
