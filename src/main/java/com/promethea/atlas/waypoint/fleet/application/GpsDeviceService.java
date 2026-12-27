package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.common.seguridad.TokenDeIngesta;
import com.promethea.atlas.waypoint.common.validacion.Imeis;
import com.promethea.atlas.waypoint.fleet.domain.DeviceAssignedToOtherVehicleException;
import com.promethea.atlas.waypoint.fleet.domain.GpsDevice;
import com.promethea.atlas.waypoint.fleet.domain.GpsDeviceInactiveException;
import com.promethea.atlas.waypoint.fleet.domain.GpsDeviceNotFoundException;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import com.promethea.atlas.waypoint.fleet.domain.VehicleAlreadyHasDeviceException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleDecommissionedException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleNotFoundException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class GpsDeviceService {

    private final GpsDeviceStore dispositivos;
    private final VehicleStore vehiculos;

    public GpsDeviceService(GpsDeviceStore dispositivos, VehicleStore vehiculos) {
        this.dispositivos = dispositivos;
        this.vehiculos = vehiculos;
    }

    public Mono<GpsDevice> registrar(String imei, String model) {
        return Mono.defer(
                () -> dispositivos.guardar(GpsDevice.nuevo(Imeis.normalizar(imei), model)));
    }

    public Mono<GpsDevice> editar(UUID id, String imei, String model) {
        return buscar(id)
                .flatMap(d -> dispositivos.guardar(d.editado(Imeis.normalizar(imei), model)));
    }

    /** Idempotente. Dar de baja libera el vehículo del dispositivo. */
    public Mono<GpsDevice> cambiarActividad(UUID id, boolean active) {
        return buscar(id)
                .flatMap(
                        d ->
                                d.active() == active
                                        ? Mono.just(d)
                                        : dispositivos.guardar(d.conActividad(active)));
    }

    /**
     * Asigna el dispositivo al vehículo. Mismo par: sin cambios. 409 si el dispositivo está de baja
     * o en otro vehículo, o si el vehículo ya tiene otro dispositivo activo; 422 si el vehículo
     * está retirado.
     */
    public Mono<GpsDevice> asignar(UUID id, UUID vehicleId) {
        return buscar(id)
                .flatMap(
                        d -> {
                            if (!d.active()) {
                                return Mono.<GpsDevice>error(
                                        () -> new GpsDeviceInactiveException(id, d.imei()));
                            }
                            if (vehicleId.equals(d.vehicleId())) {
                                return Mono.just(d);
                            }
                            if (d.vehicleId() != null) {
                                return Mono.<GpsDevice>error(
                                        () ->
                                                new DeviceAssignedToOtherVehicleException(
                                                        id, d.imei()));
                            }
                            return vehiculos
                                    .buscarPorId(vehicleId)
                                    .switchIfEmpty(
                                            Mono.error(
                                                    () -> new VehicleNotFoundException(vehicleId)))
                                    .flatMap(v -> asignarA(d, v));
                        });
    }

    private Mono<GpsDevice> asignarA(GpsDevice dispositivo, Vehicle vehiculo) {
        UUID vehicleId = Objects.requireNonNull(vehiculo.id());
        if (vehiculo.status() == VehicleStatus.DECOMMISSIONED) {
            return Mono.error(
                    () -> new VehicleDecommissionedException(vehicleId, vehiculo.plate()));
        }
        return dispositivos
                .vehiculoTieneOtroActivo(vehicleId, Objects.requireNonNull(dispositivo.id()))
                .flatMap(
                        ocupado ->
                                ocupado
                                        ? Mono.<GpsDevice>error(
                                                () ->
                                                        new VehicleAlreadyHasDeviceException(
                                                                vehicleId, vehiculo.plate()))
                                        : dispositivos.guardar(dispositivo.conVehiculo(vehicleId)));
    }

    /** Idempotente: liberar uno ya libre lo devuelve igual. */
    public Mono<GpsDevice> liberar(UUID id) {
        return buscar(id)
                .flatMap(
                        d ->
                                d.vehicleId() == null
                                        ? Mono.just(d)
                                        : dispositivos.guardar(d.conVehiculo(null)));
    }

    /**
     * Genera un token de ingesta nuevo, guarda solo su hash y lo devuelve: es la única vez que se
     * ve en claro. Regenerar invalida el anterior. 409 si el dispositivo está de baja.
     */
    public Mono<String> generarToken(UUID id) {
        return buscar(id)
                .flatMap(
                        d -> {
                            if (!d.active()) {
                                return Mono.<String>error(
                                        () -> new GpsDeviceInactiveException(id, d.imei()));
                            }
                            String token = TokenDeIngesta.generar();
                            return dispositivos
                                    .guardar(d.conTokenHash(TokenDeIngesta.hash(token)))
                                    .thenReturn(token);
                        });
    }

    public Mono<PagedResult<GpsDevice>> listar(
            @Nullable UUID vehicleId, @Nullable Boolean active, PageParams pagina) {
        return Mono.zip(
                dispositivos.listar(vehicleId, active, pagina).collectList(),
                dispositivos.contar(vehicleId, active),
                (lista, total) -> new PagedResult<>(lista, pagina.page(), pagina.size(), total));
    }

    /** 404 si no existe. */
    public Mono<GpsDevice> obtener(UUID id) {
        return buscar(id);
    }

    private Mono<GpsDevice> buscar(UUID id) {
        return dispositivos
                .buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new GpsDeviceNotFoundException(id)));
    }
}
