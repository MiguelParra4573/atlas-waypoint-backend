package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.delivery.domain.CargoExceedsCapacityException;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryNotAssignableException;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryNotFoundException;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryVehicleNotFoundException;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryWindowTemplate;
import com.promethea.atlas.waypoint.delivery.domain.DistributionCenter;
import com.promethea.atlas.waypoint.delivery.domain.InvalidDeliveryLocationException;
import com.promethea.atlas.waypoint.delivery.domain.InvalidDeliveryOriginException;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.domain.PackageManagedByWorkdayException;
import com.promethea.atlas.waypoint.delivery.domain.VehicleNotAvailableException;
import com.promethea.atlas.waypoint.fleet.application.VehiculoElegible;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class DeliveryService {

    private final DeliveryStore entregas;
    private final LocationStore puntos;
    private final FleetVehicles vehiculos;
    private final DistributionCenterStore centros;
    private final DeliveryWindowTemplateStore plantillas;

    public DeliveryService(
            DeliveryStore entregas,
            LocationStore puntos,
            FleetVehicles vehiculos,
            DistributionCenterStore centros,
            DeliveryWindowTemplateStore plantillas) {
        this.entregas = entregas;
        this.puntos = puntos;
        this.vehiculos = vehiculos;
        this.centros = centros;
        this.plantillas = plantillas;
    }

    /**
     * Datos para crear una entrega. El origen es un punto ({@code originLocationId}) o un centro
     * ({@code originCenterId}); la ventana son dos instantes explícitos o una plantilla con su
     * fecha local (P20).
     */
    public record NuevaEntrega(
            @Nullable UUID originLocationId,
            @Nullable UUID originCenterId,
            UUID destinationLocationId,
            @Nullable OffsetDateTime plannedStart,
            @Nullable OffsetDateTime plannedEnd,
            @Nullable UUID windowTemplateId,
            @Nullable LocalDate date,
            int cargoKg) {}

    public Mono<Delivery> crear(
            UUID origen, UUID destino, OffsetDateTime inicio, OffsetDateTime fin, int cargaKg) {
        return crear(new NuevaEntrega(origen, null, destino, inicio, fin, null, null, cargaKg));
    }

    public Mono<Delivery> crear(NuevaEntrega datos) {
        return Mono.fromRunnable(() -> validarCombinaciones(datos))
                .then(ventana(datos))
                .flatMap(
                        ventana ->
                                existe(datos.destinationLocationId(), "destinationLocationId")
                                        .then(origen(datos))
                                        .flatMap(
                                                origen ->
                                                        existe(origen, "originLocationId")
                                                                .then(
                                                                        Mono.fromCallable(
                                                                                () ->
                                                                                        Delivery
                                                                                                .nueva(
                                                                                                        origen,
                                                                                                        datos
                                                                                                                .destinationLocationId(),
                                                                                                        ventana
                                                                                                                .inicio(),
                                                                                                        ventana
                                                                                                                .fin())
                                                                                                .conCarga(
                                                                                                        datos
                                                                                                                .cargoKg()))))
                                        .flatMap(entregas::guardar));
    }

    private record Ventana(OffsetDateTime inicio, OffsetDateTime fin) {}

    private static void validarCombinaciones(NuevaEntrega d) {
        if (d.originLocationId() != null && d.originCenterId() != null) {
            throw new InvalidDeliveryOriginException(
                    "originCenterId",
                    "Elige un punto de entrega o un centro como origen, no los dos.");
        }
        if (d.originLocationId() == null && d.originCenterId() == null) {
            throw new InvalidDeliveryOriginException(
                    "originLocationId",
                    "Elige el origen: un punto de entrega o un centro de distribución.");
        }
        boolean explicita = d.plannedStart() != null || d.plannedEnd() != null;
        if (d.windowTemplateId() != null) {
            if (explicita) {
                throw new InvalidDeliveryOriginException(
                        "windowTemplateId",
                        "Indica la ventana con una plantilla o con las horas de inicio y fin, no"
                                + " con ambas.");
            }
            if (d.date() == null) {
                throw new InvalidDeliveryOriginException(
                        "date", "Elige la fecha para usar la plantilla de ventana.");
            }
        } else {
            if (d.date() != null) {
                throw new InvalidDeliveryOriginException(
                        "date", "La fecha solo se usa junto con una plantilla de ventana.");
            }
            if (d.plannedStart() == null) {
                throw new InvalidDeliveryOriginException(
                        "plannedStart",
                        "Indica la hora de inicio, o elige una plantilla y una fecha.");
            }
            if (d.plannedEnd() == null) {
                throw new InvalidDeliveryOriginException("plannedEnd", "Indica la hora de fin.");
            }
        }
    }

    private Mono<Ventana> ventana(NuevaEntrega d) {
        UUID plantillaId = d.windowTemplateId();
        LocalDate fecha = d.date();
        if (plantillaId == null || fecha == null) {
            return Mono.fromCallable(
                    () ->
                            new Ventana(
                                    Objects.requireNonNull(d.plannedStart()),
                                    Objects.requireNonNull(d.plannedEnd())));
        }
        return plantillas
                .buscarPorId(plantillaId)
                .filter(DeliveryWindowTemplate::active)
                .switchIfEmpty(
                        Mono.error(
                                () ->
                                        new InvalidDeliveryOriginException(
                                                "windowTemplateId",
                                                "La plantilla de ventana elegida no existe o está"
                                                        + " dada de baja.")))
                .map(p -> new Ventana(p.inicioEn(fecha), p.finEn(fecha)));
    }

    /**
     * Con centro, el origen es un {@code location} de la misma coordenada: se reutiliza el activo
     * que ya coincide en nombre y coordenadas, o se crea uno con el radio por defecto. Así {@code
     * delivery.origin_location_id} sigue siendo obligatorio y el centro no se enlaza a la entrega.
     */
    private Mono<UUID> origen(NuevaEntrega d) {
        UUID centroId = d.originCenterId();
        if (centroId == null) {
            return Mono.fromCallable(() -> Objects.requireNonNull(d.originLocationId()));
        }
        return centros.buscarPorId(centroId)
                .filter(DistributionCenter::active)
                .switchIfEmpty(
                        Mono.error(
                                () ->
                                        new InvalidDeliveryOriginException(
                                                "originCenterId",
                                                "El centro de distribución elegido no existe o está"
                                                        + " dado de baja.")))
                .flatMap(
                        centro ->
                                puntos.buscarActivoPorCoordenadas(
                                                centro.name(), centro.lat(), centro.lon())
                                        .switchIfEmpty(
                                                Mono.defer(
                                                        () ->
                                                                puntos.guardar(
                                                                        Location.nueva(
                                                                                centro.name(),
                                                                                centro.lat(),
                                                                                centro.lon(),
                                                                                LocationService
                                                                                        .RADIO_POR_DEFECTO)))))
                .map(punto -> Objects.requireNonNull(punto.id()));
    }

    private Mono<Void> existe(UUID id, String campo) {
        return puntos.buscarPorId(id)
                .filter(Location::active)
                .switchIfEmpty(Mono.error(() -> new InvalidDeliveryLocationException(campo, id)))
                .then();
    }

    public Mono<Delivery> asignar(UUID deliveryId, UUID vehicleId) {
        return entregas.buscarPorId(deliveryId)
                .switchIfEmpty(Mono.error(() -> new DeliveryNotFoundException(deliveryId)))
                .flatMap(
                        entrega -> {
                            if (entrega.esPaquete()) {
                                return Mono.error(
                                        () -> new PackageManagedByWorkdayException(deliveryId));
                            }
                            if (!entrega.admiteAsignacion()) {
                                return Mono.error(
                                        () ->
                                                new DeliveryNotAssignableException(
                                                        deliveryId, entrega.status()));
                            }
                            if (vehicleId.equals(entrega.vehicleId())) {
                                return Mono.just(entrega);
                            }
                            return vehiculos
                                    .buscar(vehicleId)
                                    .switchIfEmpty(
                                            Mono.error(
                                                    () ->
                                                            new DeliveryVehicleNotFoundException(
                                                                    vehicleId)))
                                    .flatMap(
                                            vehicle -> {
                                                if (!vehicle.recibeEntregas()) {
                                                    return Mono.error(
                                                            () ->
                                                                    new VehicleNotAvailableException(
                                                                            vehicleId));
                                                }
                                                Integer cargaKg = entrega.cargoKg();
                                                Integer capacidad = vehicle.capacityKg();
                                                if (cargaKg != null
                                                        && capacidad != null
                                                        && cargaKg > capacidad) {
                                                    return Mono.error(
                                                            () ->
                                                                    new CargoExceedsCapacityException(
                                                                            cargaKg, capacidad));
                                                }
                                                return entregas.guardar(
                                                        entrega.asignadaA(vehicleId));
                                            });
                        });
    }

    /** Entre qué vehículos se elige al asignar: los que la flota considera operativos. */
    public Flux<VehiculoElegible> vehiculosElegibles() {
        return vehiculos.elegibles();
    }

    public Mono<PagedResult<Delivery>> listar(FiltroDeEntregas filtro, PageParams pagina) {
        return Mono.zip(
                entregas.listar(filtro, pagina).collectList(),
                entregas.contar(filtro),
                (items, n) -> new PagedResult<>(items, pagina.page(), pagina.size(), n));
    }

    public Mono<PagedResult<Delivery>> pendientes(PageParams pagina) {
        var lista = entregas.pendientes(pagina);
        var total = entregas.contarPendientes();
        return Mono.zip(
                lista.collectList(),
                total,
                (items, n) -> new PagedResult<>(items, pagina.page(), pagina.size(), n));
    }

    public Mono<VehicleDeliveries> delVehiculo(UUID vehicleId) {
        var lista = entregas.delVehiculo(vehicleId);
        var activas = entregas.activasDelVehiculo(vehicleId);
        return Mono.zip(lista.collectList(), activas.collectList(), VehicleDeliveries::new);
    }
}
