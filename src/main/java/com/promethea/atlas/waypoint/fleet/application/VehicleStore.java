package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import java.util.Collection;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface VehicleStore {

    Mono<Vehicle> guardar(Vehicle vehiculo);

    Mono<Vehicle> buscarPorId(UUID id);

    Mono<Boolean> existePlaca(String plate);

    Mono<Boolean> existePlacaDeOtro(String plate, UUID id);

    /** Una página por placa de los vehículos que cumplen el filtro. */
    Flux<Vehicle> listar(FiltroDeVehiculos filtro, PageParams pagina);

    Mono<Long> contar(FiltroDeVehiculos filtro);

    /** La flota operativa por placa, con el nombre de su tipo, en una sola consulta. */
    Flux<VehiculoElegible> listarElegibles();

    /** Esos vehículos, en cualquier estado, con su conductor vigente, en una sola consulta. */
    Flux<VehiculoConConductor> listarConConductor(Collection<UUID> ids);

    /** Toda la flota operativa (sin retirados), por placa y sin paginar. */
    Flux<Vehicle> listarOperativos();

    /** Si hay vehículos no retirados con ese tipo. */
    Mono<Boolean> existenNoRetiradosDeTipo(String code);

    /** Vehículos con la geocerca asignada explícitamente (sin contar las globales). */
    Flux<Vehicle> listarAsignadosAGeocerca(UUID geofenceId, PageParams pagina);

    Mono<Long> contarAsignadosAGeocerca(UUID geofenceId);

    /**
     * Cambia el estado solo si en la base sigue en {@code esperado}: un UPDATE condicional.
     * Devuelve {@code false}, sin escribir, si ya estaba en otro.
     */
    Mono<Boolean> cambiarEstadoSi(UUID id, VehicleStatus esperado, VehicleStatus nuevo);

    /**
     * {@code true} si el vehículo existe y no está dado de baja, dejando su fila bloqueada contra
     * cambios ({@code FOR SHARE}) hasta el fin de la transacción.
     */
    Mono<Boolean> bloquearOperativo(UUID id);
}
