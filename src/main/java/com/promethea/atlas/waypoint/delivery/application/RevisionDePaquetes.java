package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.common.validacion.Placas;
import com.promethea.atlas.waypoint.delivery.application.WorkdayStore.JornadaVigente;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryWindowTemplate;
import com.promethea.atlas.waypoint.delivery.domain.DistributionCenter;
import com.promethea.atlas.waypoint.delivery.domain.InvalidDeliveryOriginException;
import com.promethea.atlas.waypoint.delivery.domain.PackageListTooLargeException;
import com.promethea.atlas.waypoint.delivery.domain.WorkSchedule;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStatus;
import com.promethea.atlas.waypoint.fleet.application.VehiculoElegible;
import com.promethea.atlas.waypoint.place.application.AddressLocation;
import com.promethea.atlas.waypoint.place.application.AddressLookup;
import com.promethea.atlas.waypoint.place.application.AddressMatch;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Revisa una lista de paquetes sin guardar nada (P23, etapas 1 y 2). El guardado la vuelve a pasar
 * por aquí.
 *
 * <p>Lee la base un número fijo de veces, tenga las filas que tenga: centro, horario, vehículos,
 * códigos usados y jornadas. Aparte está la búsqueda de cada dirección distinta, que hace {@link
 * AddressLookup}.
 */
@Service
public class RevisionDePaquetes {

    public static final int FILAS_MAXIMAS = 500;
    public static final int PARADAS_MAXIMAS = 50;

    private final DistributionCenterStore centros;
    private final WorkScheduleService horarios;
    private final FleetVehicles vehiculos;
    private final WorkdayStore jornadas;
    private final AddressLookup direcciones;
    private final Clock reloj;

    public RevisionDePaquetes(
            DistributionCenterStore centros,
            WorkScheduleService horarios,
            FleetVehicles vehiculos,
            WorkdayStore jornadas,
            AddressLookup direcciones,
            Clock reloj) {
        this.centros = centros;
        this.horarios = horarios;
        this.vehiculos = vehiculos;
        this.jornadas = jornadas;
        this.direcciones = direcciones;
        this.reloj = reloj;
    }

    public Mono<Revision> revisar(UUID centerId, List<FilaPegada> pegadas) {
        if (pegadas.size() > FILAS_MAXIMAS) {
            return Mono.error(() -> new PackageListTooLargeException(FILAS_MAXIMAS));
        }
        return centroActivo(centerId)
                .zipWhen(centro -> horarios.vigente(centerId))
                .flatMap(
                        t -> {
                            List<FilaEnRevision> filas = leer(pegadas, t.getT2());
                            return completar(centerId, filas)
                                    .map(
                                            cargas ->
                                                    new Revision(
                                                            t.getT1(),
                                                            t.getT2(),
                                                            filas.stream()
                                                                    .map(FilaEnRevision::resultado)
                                                                    .toList(),
                                                            cargas));
                        });
    }

    private Mono<DistributionCenter> centroActivo(UUID id) {
        return centros.buscarPorId(id)
                .filter(DistributionCenter::active)
                .switchIfEmpty(
                        Mono.error(
                                () ->
                                        new InvalidDeliveryOriginException(
                                                "centerId",
                                                "El centro de distribución elegido no existe o está"
                                                        + " dado de baja.")));
    }

    private List<FilaEnRevision> leer(List<FilaPegada> pegadas, WorkSchedule horario) {
        LocalDate hoy = LocalDate.now(reloj.withZone(DeliveryWindowTemplate.ZONA));
        return pegadas.stream().map(pegada -> new FilaEnRevision(pegada, hoy, horario)).toList();
    }

    private Mono<List<Revision.CargaDelDia>> completar(UUID centerId, List<FilaEnRevision> filas) {
        return vehiculos
                .elegibles()
                .collectMap(vehiculo -> Placas.normalizar(vehiculo.plate()))
                .doOnNext(porPlaca -> filas.forEach(fila -> revisarVehiculo(fila, porPlaca)))
                .then(Mono.defer(() -> revisarCodigos(filas)))
                .then(Mono.defer(() -> ubicar(filas)))
                .then(Mono.defer(() -> cargas(centerId, filas)));
    }

    private static void revisarVehiculo(
            FilaEnRevision fila, Map<String, VehiculoElegible> porPlaca) {
        String placa = fila.placa;
        if (placa == null) {
            return;
        }
        VehiculoElegible vehiculo = porPlaca.get(placa);
        fila.vehiculo = vehiculo;
        if (vehiculo == null) {
            fila.error(
                    "plate",
                    Placas.esValida(placa)
                            ? "No hay ningún vehículo en la flota con esa placa."
                            : "Placa: usa ABC-123 o ABC-1234, con una letra de provincia válida.");
        } else if (!vehiculo.recibeEntregas()) {
            fila.error("plate", "El vehículo no está operativo: no puede recibir paquetes.");
        }
    }

    private Mono<Void> revisarCodigos(List<FilaEnRevision> filas) {
        Map<String, Long> veces =
                filas.stream()
                        .map(fila -> fila.codigo)
                        .filter(Objects::nonNull)
                        .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        return jornadas.ultimosIntentos(veces.keySet())
                .filter(intento -> !intento.reusable())
                .collectMap(
                        WorkdayStore.UltimoIntento::packageCode, WorkdayStore.UltimoIntento::status)
                .doOnNext(usados -> filas.forEach(fila -> revisarCodigo(fila, veces, usados)))
                .then();
    }

    private static void revisarCodigo(
            FilaEnRevision fila, Map<String, Long> veces, Map<String, DeliveryStatus> usados) {
        String codigo = fila.codigo;
        if (codigo == null) {
            return;
        }
        if (veces.getOrDefault(codigo, 0L) > 1) {
            fila.error("code", "El código está repetido en la lista.");
        }
        DeliveryStatus ultimo = usados.get(codigo);
        if (ultimo == DeliveryStatus.NOT_DELIVERED) {
            fila.error(
                    "code",
                    "Este paquete no se entregó: reprográmalo en vez de cargarlo de nuevo.");
        } else if (ultimo != null) {
            fila.error("code", "Ya hay un paquete con este código.");
        }
    }

    private Mono<Void> ubicar(List<FilaEnRevision> filas) {
        List<FilaEnRevision> porBuscar =
                filas.stream().filter(fila -> fila.buscarDireccion).toList();
        return direcciones
                .buscar(
                        porBuscar.stream()
                                .map(fila -> Objects.requireNonNull(fila.direccion))
                                .toList())
                .doOnNext(
                        halladas -> {
                            for (int i = 0; i < porBuscar.size(); i++) {
                                ubicar(porBuscar.get(i), halladas.get(i));
                            }
                        })
                .then();
    }

    private static void ubicar(FilaEnRevision fila, AddressMatch hallada) {
        AddressLocation lugar = hallada.location();
        fila.ubicacion = lugar == null ? null : punto(lugar);
        fila.candidatos = hallada.candidates().stream().map(RevisionDePaquetes::punto).toList();
    }

    private static Revision.Punto punto(AddressLocation lugar) {
        return FilaEnRevision.punto(lugar.lat(), lugar.lon(), lugar.text());
    }

    // ---------- por vehículo y día ----------

    private record VehiculoYDia(UUID vehiculo, LocalDate fecha) {}

    private Mono<List<Revision.CargaDelDia>> cargas(UUID centerId, List<FilaEnRevision> filas) {
        Map<VehiculoYDia, List<FilaEnRevision>> porDia = new LinkedHashMap<>();
        for (FilaEnRevision fila : filas) {
            VehiculoElegible vehiculo = fila.vehiculo;
            LocalDate fecha = fila.fecha;
            if (vehiculo != null && fecha != null) {
                porDia.computeIfAbsent(
                                new VehiculoYDia(vehiculo.id(), fecha), dia -> new ArrayList<>())
                        .add(fila);
            }
        }
        return jornadas.vigentes(
                        porDia.keySet().stream().map(VehiculoYDia::vehiculo).distinct().toList(),
                        porDia.keySet().stream().map(VehiculoYDia::fecha).distinct().toList())
                .collectMap(jornada -> new VehiculoYDia(jornada.vehicleId(), jornada.date()))
                .map(
                        existentes ->
                                porDia.entrySet().stream()
                                        .map(
                                                dia ->
                                                        carga(
                                                                centerId,
                                                                dia.getValue(),
                                                                existentes.get(dia.getKey())))
                                        .toList());
    }

    /** Las filas son de un mismo vehículo y día: hay al menos una. */
    private static Revision.CargaDelDia carga(
            UUID centerId, List<FilaEnRevision> filas, @Nullable JornadaVigente existente) {
        VehiculoElegible vehiculo = Objects.requireNonNull(filas.get(0).vehiculo);
        JornadaVigente borrador = null;
        if (existente != null
                && existente.status() == WorkdayStatus.DRAFT
                && existente.centerId().equals(centerId)) {
            borrador = existente;
        } else if (existente != null) {
            String motivo = yaNoAdmite(existente);
            filas.forEach(fila -> fila.error("plate", motivo));
        }
        revisarParadas(filas, borrador);
        int total =
                (borrador == null ? 0 : borrador.totalKg())
                        + filas.stream()
                                .map(fila -> fila.cargaKg)
                                .filter(Objects::nonNull)
                                .mapToInt(Integer::intValue)
                                .sum();
        Integer capacidad = vehiculo.capacityKg();
        return new Revision.CargaDelDia(
                vehiculo.id(),
                vehiculo.plate(),
                Objects.requireNonNull(filas.get(0).fecha),
                total,
                capacidad,
                capacidad == null ? 0 : Math.max(0, total - capacidad),
                existente == null ? null : existente.id());
    }

    private static String yaNoAdmite(JornadaVigente existente) {
        return switch (existente.status()) {
            case DRAFT ->
                    "El vehículo ya tiene una ruta en borrador ese día desde "
                            + existente.centerName()
                            + ".";
            case CONFIRMED ->
                    "El vehículo ya tiene una ruta confirmada ese día: reábrela para sumar"
                            + " paquetes.";
            case IN_PROGRESS -> "El vehículo ya salió en su ruta de ese día.";
            case CLOSED -> "La ruta de ese vehículo y día ya está cerrada.";
            case CANCELLED ->
                    throw new IllegalStateException("Una jornada cancelada no está vigente");
        };
    }

    /**
     * Una parada es una ubicación; sin ubicar todavía, una dirección escrita. Da error a las filas
     * que abrirían una parada de más.
     */
    private static void revisarParadas(
            List<FilaEnRevision> filas, @Nullable JornadaVigente borrador) {
        Set<String> paradas = new HashSet<>();
        if (borrador != null) {
            borrador.paradas().forEach(parada -> paradas.add(parada.lat() + "," + parada.lon()));
        }
        for (FilaEnRevision fila : filas) {
            Revision.Punto punto = fila.ubicacion;
            String direccion = fila.direccion;
            if (punto == null && direccion == null) {
                continue;
            }
            String parada =
                    punto != null
                            ? punto.lat() + "," + punto.lon()
                            : Objects.requireNonNull(direccion).toLowerCase(Locale.ROOT);
            if (paradas.size() < PARADAS_MAXIMAS) {
                paradas.add(parada);
            } else if (!paradas.contains(parada)) {
                fila.error(
                        "address",
                        "Con esta dirección el vehículo pasaría de "
                                + PARADAS_MAXIMAS
                                + " paradas ese día.");
            }
        }
    }
}
