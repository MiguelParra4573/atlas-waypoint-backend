package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.application.CondicionDeRegla.Veredicto;
import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Feriado;
import com.promethea.atlas.waypoint.alert.domain.Horario;
import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * La parte de P14 para {@code ZONE_ENTRY} y {@code OFF_HOURS}: una alerta abierta por vehículo y
 * regla. Las reglas salen de la caché y el horario se mira antes que la zona, así que sin reglas en
 * horario la posición no consulta nada más.
 *
 * <p>El horario se mira con la hora de la posición, pero nunca posterior a la del servidor: un GPS
 * adelantado no abre una franja que aún no empieza.
 *
 * <p>Una posición con más de 2 minutos de atraso abre pero no cierra. Fuera del horario no se
 * decide aquí: lo cierra {@link CierreDeReglasPropias}. Un fallo se registra y no tumba la ingesta.
 */
@Service
public class DeteccionPorRegla {

    private static final Logger LOG = LoggerFactory.getLogger(DeteccionPorRegla.class);

    private record Dictamen(ReglaDeAlerta regla, Veredicto veredicto) {}

    private final ReglasDeAlerta reglas;
    private final DatosDeVehiculos vehiculos;
    private final Map<AlertType, CondicionDeRegla> condiciones = new EnumMap<>(AlertType.class);
    private final AlertStore alertas;
    private final AlertService servicio;
    private final Clock reloj;

    public DeteccionPorRegla(
            ReglasDeAlerta reglas,
            DatosDeVehiculos vehiculos,
            List<CondicionDeRegla> condiciones,
            AlertStore alertas,
            AlertService servicio,
            Clock reloj) {
        this.reglas = reglas;
        this.vehiculos = vehiculos;
        condiciones.forEach(condicion -> this.condiciones.put(condicion.tipo(), condicion));
        this.alertas = alertas;
        this.servicio = servicio;
        this.reloj = reloj;
    }

    public Mono<Void> evaluar(PosicionEvaluada posicion) {
        return Mono.defer(reglas::activasSinFabrica)
                .filter(activas -> !activas.isEmpty())
                .flatMap(activas -> dictamenes(activas, posicion))
                .filter(dictamenes -> !dictamenes.isEmpty())
                .flatMap(dictamenes -> aplicar(posicion, dictamenes))
                .onErrorResume(
                        error -> {
                            LOG.warn("No se pudieron evaluar las reglas propias", error);
                            return Mono.empty();
                        });
    }

    private Mono<List<Dictamen>> dictamenes(
            List<ReglaDeAlerta> activas, PosicionEvaluada posicion) {
        LocalDate fecha = posicion.ts().atZoneSameInstant(Feriado.ZONA).toLocalDate();
        return vehiculos
                .vehiculo(posicion.vehicleId(), fecha)
                .filter(VehiculoVigilado::operativo)
                .flatMapMany(
                        vehiculo ->
                                Flux.fromIterable(activas)
                                        .filter(r -> r.vehicleTypes().contains(vehiculo.tipo())))
                .filter(regla -> enHorario(regla, sinAdelanto(posicion.ts())))
                .concatMap(regla -> dictamen(regla, posicion))
                .collectList();
    }

    private OffsetDateTime sinAdelanto(OffsetDateTime momento) {
        OffsetDateTime ahora = OffsetDateTime.now(reloj);
        return momento.isAfter(ahora) ? ahora : momento;
    }

    private static boolean enHorario(ReglaDeAlerta regla, OffsetDateTime momento) {
        Horario horario = regla.horario();
        return horario == null || horario.incluye(momento);
    }

    private Mono<Dictamen> dictamen(ReglaDeAlerta regla, PosicionEvaluada posicion) {
        return Mono.justOrEmpty(condiciones.get(regla.type()))
                .flatMap(condicion -> condicion.evaluar(regla, posicion))
                .filter(
                        veredicto ->
                                veredicto == Veredicto.ABRE
                                        || !PicoYPlacaRule.atrasada(posicion, reloj.instant()))
                .map(veredicto -> new Dictamen(regla, veredicto))
                .onErrorResume(
                        error -> {
                            LOG.warn("No se pudo evaluar la regla {}", regla.id(), error);
                            return Mono.empty();
                        });
    }

    /** Una sola consulta de las abiertas del vehículo para todas las reglas. */
    private Mono<Void> aplicar(PosicionEvaluada posicion, List<Dictamen> dictamenes) {
        return alertas.abiertasDeRegla(posicion.vehicleId())
                .collectList()
                .flatMapMany(
                        abiertas ->
                                Flux.fromIterable(dictamenes)
                                        .concatMap(d -> aplicar(posicion, d, abiertas)))
                .then();
    }

    private Mono<Void> aplicar(PosicionEvaluada posicion, Dictamen dictamen, List<Alert> abiertas) {
        ReglaDeAlerta regla = dictamen.regla();
        UUID id = Objects.requireNonNull(regla.id());
        Mono<Alert> abierta =
                Mono.justOrEmpty(abiertas.stream().filter(a -> id.equals(a.ruleId())).findFirst());
        if (dictamen.veredicto() == Veredicto.CIERRA) {
            return abierta.flatMap(a -> servicio.resolver(Objects.requireNonNull(a.id()))).then();
        }
        return abierta.flatMap(
                        a ->
                                alertas.refrescar(
                                                Objects.requireNonNull(a.id()),
                                                OffsetDateTime.now(reloj))
                                        .thenReturn(true))
                .switchIfEmpty(Mono.defer(() -> crear(posicion, regla, id)))
                .then();
    }

    private Mono<Boolean> crear(PosicionEvaluada posicion, ReglaDeAlerta regla, UUID id) {
        Alert nueva =
                Alert.deRegla(
                        posicion.vehicleId(),
                        regla.type(),
                        regla.severity(),
                        id,
                        Objects.requireNonNull(regla.name()));
        // Otra lectura la creó primero: el índice único ya dejó una sola.
        return motivo(regla, posicion)
                .flatMap(motivo -> servicio.crear(nueva.conMotivo(motivo)))
                .thenReturn(true)
                .onErrorResume(DuplicateKeyException.class, error -> Mono.just(false));
    }

    /** Un motivo incompleto no impide abrir la alerta. */
    private Mono<MotivoDeAlerta> motivo(ReglaDeAlerta regla, PosicionEvaluada posicion) {
        return Mono.justOrEmpty(condiciones.get(regla.type()))
                .flatMap(condicion -> condicion.motivo(regla, posicion))
                .onErrorResume(
                        error -> {
                            LOG.warn("No se pudo leer el motivo de la regla {}", regla.id(), error);
                            return Mono.empty();
                        })
                .defaultIfEmpty(MotivoDeAlerta.en(posicion.punto()));
    }
}
