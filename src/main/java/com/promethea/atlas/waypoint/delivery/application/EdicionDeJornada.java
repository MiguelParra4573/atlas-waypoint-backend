package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.Workday;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayChangedException;
import com.promethea.atlas.waypoint.fleet.application.VehiculoConConductor;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Cambia a mano el plan de una jornada en borrador: el orden de sus paradas y sus paquetes (P23,
 * etapas 4 y 5). El motor de rutas se consulta antes de la transacción, y si no responde el cambio
 * se guarda igual, sin trazo.
 */
@Service
public class EdicionDeJornada {

    private final WorkdayService consulta;
    private final WorkdayStore jornadas;
    private final RevisionDePaquetes revision;
    private final FleetVehicles vehiculos;
    private final PlanificadorDeJornadas planificador;

    public EdicionDeJornada(
            WorkdayService consulta,
            WorkdayStore jornadas,
            RevisionDePaquetes revision,
            FleetVehicles vehiculos,
            PlanificadorDeJornadas planificador) {
        this.consulta = consulta;
        this.jornadas = jornadas;
        this.revision = revision;
        this.vehiculos = vehiculos;
        this.planificador = planificador;
    }

    /**
     * Los datos de un paquete suelto, como texto, igual que en {@link FilaPegada}. El día y el
     * vehículo son los de la jornada.
     */
    public record PaqueteSuelto(
            @Nullable String code,
            @Nullable String recipient,
            @Nullable String address,
            @Nullable String cargoKg,
            @Nullable String windowStart,
            @Nullable String windowEnd,
            @Nullable String lat,
            @Nullable String lon) {

        private FilaPegada en(Workday jornada, String placa) {
            return new FilaPegada(
                    jornada.date().toString(),
                    placa,
                    code,
                    recipient,
                    address,
                    cargoKg,
                    windowStart,
                    windowEnd,
                    lat,
                    lon);
        }
    }

    public Mono<JornadaDetallada> ordenar(UUID id, int version, List<UUID> stopIds) {
        return cambiar(id, version, jornada -> Mono.just(jornada.enOrden(stopIds)));
    }

    /** Pasa por la misma revisión que una fila de la lista. Una parada nueva va al final. */
    public Mono<JornadaDetallada> agregar(UUID id, int version, PaqueteSuelto paquete) {
        return cambiar(
                id,
                version,
                jornada ->
                        placa(jornada)
                                .flatMap(
                                        placa ->
                                                revision.revisar(
                                                        jornada.centerId(),
                                                        List.of(paquete.en(jornada, placa))))
                                .doOnNext(revisada -> revisada.exigirSinErrores(fila -> ""))
                                .map(revisada -> revisada.filas().get(0).sumarA(jornada)));
    }

    public Mono<JornadaDetallada> quitar(UUID id, int version, UUID deliveryId) {
        return cambiar(id, version, jornada -> Mono.just(jornada.sinPaquete(deliveryId)));
    }

    private Mono<JornadaDetallada> cambiar(
            UUID id, int version, Function<Workday, Mono<Workday>> cambio) {
        return consulta.leer(id, version)
                .doOnNext(Workday::exigirBorrador)
                .flatMap(
                        antes ->
                                cambio.apply(antes)
                                        .flatMap(this::conTrazo)
                                        .flatMap(
                                                despues ->
                                                        despues.equals(antes)
                                                                ? Mono.just(antes)
                                                                : guardar(despues)))
                .flatMap(consulta::detallar);
    }

    private Mono<Workday> conTrazo(Workday jornada) {
        return jornada.route() != null ? Mono.just(jornada) : planificador.trazar(jornada);
    }

    /** Si se bloquea con una carga masiva y pierde, sale como conflicto. */
    private Mono<Workday> guardar(Workday jornada) {
        return jornadas.guardarPlan(jornada)
                .onErrorMap(ConcurrencyFailureException.class, e -> new WorkdayChangedException());
    }

    private Mono<String> placa(Workday jornada) {
        return vehiculos
                .conConductor(List.of(jornada.vehicleId()))
                .single()
                .map(VehiculoConConductor::plate);
    }
}
