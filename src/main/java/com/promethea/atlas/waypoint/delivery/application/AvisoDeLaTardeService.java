package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.DeliveryWindowTemplate;
import com.promethea.atlas.waypoint.delivery.domain.DistributionCenter;
import com.promethea.atlas.waypoint.delivery.domain.WorkSchedule;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStatus;
import com.promethea.atlas.waypoint.fleet.application.VehiculoElegible;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * El aviso de la tarde anterior (P23). Se calcula al consultarlo: no se guarda ni lo genera una
 * tarea.
 */
@Service
public class AvisoDeLaTardeService {

    /** Cubre los 14 días en que se busca el laborable siguiente y el anterior. */
    private static final int DIAS_DE_FERIADOS = 14;

    private final WorkScheduleService horarios;
    private final DistributionCenterStore centros;
    private final Feriados feriados;
    private final WorkdayService jornadas;
    private final WorkdayStore paquetes;
    private final FleetVehicles vehiculos;
    private final Clock reloj;

    public AvisoDeLaTardeService(
            WorkScheduleService horarios,
            DistributionCenterStore centros,
            Feriados feriados,
            WorkdayService jornadas,
            WorkdayStore paquetes,
            FleetVehicles vehiculos,
            Clock reloj) {
        this.horarios = horarios;
        this.centros = centros;
        this.feriados = feriados;
        this.jornadas = jornadas;
        this.paquetes = paquetes;
        this.vehiculos = vehiculos;
        this.reloj = reloj;
    }

    public Mono<AvisoDeLaTarde> actual() {
        return Mono.defer(() -> abiertos(reloj.instant()))
                .flatMap(
                        porFecha ->
                                porFecha.isEmpty()
                                        ? Mono.just(new AvisoDeLaTarde(List.of(), List.of()))
                                        : armar(porFecha));
    }

    /** Por cada fecha con el aviso abierto, los centros que la avisan. */
    private Mono<Map<LocalDate, Set<UUID>>> abiertos(Instant ahora) {
        LocalDate hoy = LocalDate.ofInstant(ahora, DeliveryWindowTemplate.ZONA);
        return centros.activos()
                .collectList()
                .flatMap(
                        activos ->
                                activos.isEmpty()
                                        ? Mono.just(Map.of())
                                        : Mono.zip(
                                                        horarios.listar().collectList(),
                                                        feriados.entre(
                                                                        hoy.minusDays(
                                                                                DIAS_DE_FERIADOS),
                                                                        hoy.plusDays(
                                                                                DIAS_DE_FERIADOS))
                                                                .collect(Collectors.toSet()))
                                                .map(
                                                        t ->
                                                                porFecha(
                                                                        activos, t.getT1(),
                                                                        t.getT2(), ahora)));
    }

    private static Map<LocalDate, Set<UUID>> porFecha(
            List<DistributionCenter> activos,
            List<WorkSchedule> horarios,
            Set<LocalDate> feriados,
            Instant ahora) {
        // El general viene primero en la lista y es el único sin centro.
        WorkSchedule general = horarios.get(0);
        Map<UUID, WorkSchedule> propios =
                horarios.stream()
                        .skip(1)
                        .collect(
                                Collectors.toMap(
                                        h -> Objects.requireNonNull(h.centerId()),
                                        Function.identity()));
        Map<LocalDate, Set<UUID>> porFecha = new TreeMap<>();
        for (DistributionCenter centro : activos) {
            UUID id = Objects.requireNonNull(centro.id());
            propios.getOrDefault(id, general)
                    .fechaAvisada(ahora, feriados)
                    .ifPresent(f -> porFecha.computeIfAbsent(f, k -> new HashSet<>()).add(id));
        }
        return porFecha;
    }

    private Mono<AvisoDeLaTarde> armar(Map<LocalDate, Set<UUID>> porFecha) {
        return vehiculos
                .elegibles()
                .filter(VehiculoElegible::recibeEntregas)
                .collectList()
                .flatMap(
                        flota ->
                                Flux.fromIterable(porFecha.entrySet())
                                        .concatMap(e -> delDia(e.getKey(), e.getValue(), flota))
                                        .collectList())
                .zipWhen(avisos -> paquetes.sinProgramar().collectList())
                .map(t -> new AvisoDeLaTarde(t.getT1(), t.getT2()));
    }

    private Mono<AvisoDeLaTarde.PorFecha> delDia(
            LocalDate fecha, Set<UUID> conAviso, List<VehiculoElegible> flota) {
        return jornadas.listar(new FiltroDeJornadas(fecha, fecha, null, null))
                .map(delDia -> aviso(fecha, conAviso, flota, delDia));
    }

    private static AvisoDeLaTarde.PorFecha aviso(
            LocalDate fecha,
            Set<UUID> conAviso,
            List<VehiculoElegible> flota,
            List<JornadaEnLista> delDia) {
        List<JornadaEnLista> propias =
                delDia.stream().filter(j -> conAviso.contains(j.resumen().centerId())).toList();
        List<AvisoDeLaTarde.RutaConProblemas> conProblemas = new ArrayList<>();
        for (JornadaEnLista j : propias) {
            List<ProblemaDeJornada> impiden =
                    j.problemas().stream().filter(ProblemaDeJornada::impideSalir).toList();
            if (j.resumen().status() == WorkdayStatus.CONFIRMED && !impiden.isEmpty()) {
                conProblemas.add(
                        new AvisoDeLaTarde.RutaConProblemas(
                                j.resumen().id(),
                                j.vehiculo().plate(),
                                j.resumen().centerName(),
                                impiden));
            }
        }
        Set<UUID> conRuta =
                delDia.stream()
                        .filter(j -> j.resumen().status() != WorkdayStatus.CANCELLED)
                        .map(j -> j.resumen().vehicleId())
                        .collect(Collectors.toSet());
        return new AvisoDeLaTarde.PorFecha(
                fecha,
                propias.stream()
                        .filter(j -> j.resumen().status() == WorkdayStatus.DRAFT)
                        .map(
                                j ->
                                        new AvisoDeLaTarde.Ruta(
                                                j.resumen().id(),
                                                j.vehiculo().plate(),
                                                j.resumen().centerName()))
                        .toList(),
                conProblemas,
                flota.stream()
                        .filter(v -> !conRuta.contains(v.id()))
                        .sorted(Comparator.comparing(VehiculoElegible::plate))
                        .map(v -> new AvisoDeLaTarde.Vehiculo(v.id(), v.plate()))
                        .toList());
    }
}
