package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Feriado;
import com.promethea.atlas.waypoint.alert.domain.Horario;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Caso de uso del barrido de {@code ZONE_ENTRY} y {@code OFF_HOURS}: cierra las alertas abiertas
 * cuya regla ya no rige (borrada, apagada, fuera de horario, el vehículo cambió de tipo o se dio de
 * baja) o cuya condición venció sin posiciones (zona desactivada, 10 minutos sin moverse). Salir de
 * la zona no lo ve el barrido: lo cierra {@link ZoneEntryRule} con la posición.
 *
 * <p>La detección mira la hora de la posición y el barrido la del servidor. Para que un GPS
 * atrasado o un volcado de posiciones guardadas no abran y cierren la alerta a cada minuto, el fin
 * de la franja no la cierra mientras se haya repetido hace menos de un periodo de barrido.
 *
 * <p>Las reglas se leen de la base y no de la caché: sin ella la caché queda vacía y parecerían
 * borradas. Si no se puede leer algún dato, la alerta se deja como está.
 */
@Service
@EnableConfigurationProperties(BarridoReglasPropiasProperties.class)
public class CierreDeReglasPropias {

    private static final Logger LOG = LoggerFactory.getLogger(CierreDeReglasPropias.class);

    private final AlertStore alertas;
    private final AlertService servicio;
    private final ReglaDeAlertaStore reglas;
    private final DatosDeVehiculos vehiculos;
    private final Map<AlertType, CondicionDeRegla> condiciones = new EnumMap<>(AlertType.class);
    private final Duration periodo;
    private final Clock reloj;

    public CierreDeReglasPropias(
            AlertStore alertas,
            AlertService servicio,
            ReglaDeAlertaStore reglas,
            DatosDeVehiculos vehiculos,
            List<CondicionDeRegla> condiciones,
            BarridoReglasPropiasProperties propiedades,
            Clock reloj) {
        this.alertas = alertas;
        this.servicio = servicio;
        this.reglas = reglas;
        this.vehiculos = vehiculos;
        condiciones.forEach(condicion -> this.condiciones.put(condicion.tipo(), condicion));
        this.periodo = propiedades.barrido();
        this.reloj = reloj;
    }

    /** Una pasada: vacío cuando terminó de revisar todas las abiertas. */
    public Mono<Void> barrer() {
        return Flux.just(AlertType.ZONE_ENTRY, AlertType.OFF_HOURS)
                .concatMap(alertas::abiertasDeTipo)
                .collectList()
                .filter(abiertas -> !abiertas.isEmpty())
                .flatMap(this::revisar);
    }

    /** Las reglas se leen después que las alertas: la de una alerta abierta ya existía. */
    private Mono<Void> revisar(List<Alert> abiertas) {
        OffsetDateTime ahora = OffsetDateTime.now(reloj);
        return reglas.listar()
                .filter(regla -> !regla.deFabrica())
                .collectMap(regla -> Objects.requireNonNull(regla.id()))
                .flatMapMany(
                        propias ->
                                Flux.fromIterable(abiertas)
                                        .concatMap(a -> revisar(a, reglaDe(a, propias), ahora)))
                .then();
    }

    private static @Nullable ReglaDeAlerta reglaDe(Alert alerta, Map<UUID, ReglaDeAlerta> propias) {
        return propias.get(Objects.requireNonNull(alerta.ruleId()));
    }

    private Mono<Void> revisar(Alert alerta, @Nullable ReglaDeAlerta regla, OffsetDateTime ahora) {
        Mono<Boolean> sigue =
                regla == null || !regla.enabled() ? Mono.just(false) : sigue(alerta, regla, ahora);
        return sigue.filter(vigente -> !vigente)
                .flatMap(vigente -> servicio.resolver(Objects.requireNonNull(alerta.id())))
                .then()
                .onErrorResume(
                        error -> {
                            LOG.warn("No se pudo revisar la alerta {}", alerta.id(), error);
                            return Mono.empty();
                        });
    }

    private boolean repetidaHacePoco(Alert alerta, OffsetDateTime ahora) {
        OffsetDateTime repetida = alerta.lastSeenAt();
        return repetida != null && repetida.plus(periodo).isAfter(ahora);
    }

    private Mono<Boolean> sigue(Alert alerta, ReglaDeAlerta regla, OffsetDateTime ahora) {
        Horario horario = regla.horario();
        if (horario != null && !horario.incluye(ahora) && !repetidaHacePoco(alerta, ahora)) {
            return Mono.just(false);
        }
        return vehiculos
                .vehiculo(alerta.vehicleId(), ahora.atZoneSameInstant(Feriado.ZONA).toLocalDate())
                .map(v -> v.operativo() && regla.vehicleTypes().contains(v.tipo()))
                .defaultIfEmpty(false)
                .flatMap(
                        aplica ->
                                aplica
                                        ? Mono.justOrEmpty(condiciones.get(regla.type()))
                                                .flatMap(
                                                        c ->
                                                                c.sigueCumpliendose(
                                                                        regla,
                                                                        alerta,
                                                                        ahora.toInstant()))
                                        : Mono.just(false));
    }
}
