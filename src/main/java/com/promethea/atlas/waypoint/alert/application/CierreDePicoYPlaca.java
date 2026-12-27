package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.ConfiguracionPicoYPlaca;
import com.promethea.atlas.waypoint.alert.domain.Feriado;
import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Caso de uso del barrido de {@code PICO_Y_PLACA}: cierra las alertas abiertas cuya restricción ya
 * no rige ahora (terminó la franja, es feriado, hay exención, cambió el tipo o el dígito, el
 * vehículo se dio de baja o ya no hay zona), aunque el vehículo no envíe posiciones. Salir de la
 * zona no lo ve el barrido: lo cierra {@link PicoYPlacaRule} con la posición.
 *
 * <p>Una posición atrasada de dentro de la franja que llega cuando ya terminó abre su alerta, y
 * este barrido la cierra en la pasada siguiente.
 *
 * <p>Si no se puede leer algún dato, la alerta se deja como está.
 */
@Service
@EnableConfigurationProperties(BarridoPicoYPlacaProperties.class)
public class CierreDePicoYPlaca {

    private static final Logger LOG = LoggerFactory.getLogger(CierreDePicoYPlaca.class);

    private final AlertStore alertas;
    private final AlertService servicio;
    private final ConfiguracionDePicoYPlaca configuracion;
    private final RestriccionPicoYPlaca restriccion;
    private final ZonaDeRestriccion zona;
    private final Clock reloj;

    public CierreDePicoYPlaca(
            AlertStore alertas,
            AlertService servicio,
            ConfiguracionDePicoYPlaca configuracion,
            RestriccionPicoYPlaca restriccion,
            ZonaDeRestriccion zona,
            Clock reloj) {
        this.alertas = alertas;
        this.servicio = servicio;
        this.configuracion = configuracion;
        this.restriccion = restriccion;
        this.zona = zona;
        this.reloj = reloj;
    }

    /** Una pasada: vacío cuando terminó de revisar todas las abiertas. */
    public Mono<Void> barrer() {
        return Mono.defer(
                () -> {
                    ZonedDateTime ahora = ZonedDateTime.ofInstant(reloj.instant(), Feriado.ZONA);
                    return alertas.abiertasDeTipo(AlertType.PICO_Y_PLACA)
                            .concatMap(alerta -> revisar(alerta, ahora))
                            .then();
                });
    }

    private Mono<Void> revisar(Alert alerta, ZonedDateTime ahora) {
        UUID vehiculo = alerta.vehicleId();
        return configuracion
                .vigente()
                .flatMap(c -> sigueRigiendo(c, vehiculo, ahora))
                .filter(rige -> !rige)
                .flatMap(rige -> servicio.resolverAbierta(vehiculo, AlertType.PICO_Y_PLACA))
                .onErrorResume(
                        error -> {
                            LOG.warn("No se pudo revisar la alerta {}", alerta.id(), error);
                            return Mono.empty();
                        });
    }

    private Mono<Boolean> sigueRigiendo(
            ConfiguracionPicoYPlaca actual, UUID vehiculo, ZonedDateTime ahora) {
        UUID geocerca = actual.geofenceId();
        if (geocerca == null) {
            return Mono.just(false);
        }
        return restriccion
                .rige(actual, vehiculo, ahora)
                .flatMap(rige -> rige ? zona.activa(geocerca) : Mono.just(false));
    }
}
