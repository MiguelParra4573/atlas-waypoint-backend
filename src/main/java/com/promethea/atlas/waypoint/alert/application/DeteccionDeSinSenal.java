package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.application.UltimasSenales.UltimaSenal;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Candidata;
import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Objects;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Caso de uso del barrido de {@code NO_SIGNAL} (G-WPT-036): revisa la última posición de cada
 * vehículo operativo y, si pasó más del umbral, registra la alerta por la misma vía que las demás
 * reglas, así que la deduplicación es la de siempre. El cierre no es de este barrido: lo hace
 * {@link NoSignalRule} cuando vuelve a llegar una posición.
 */
@Service
@EnableConfigurationProperties(SinSenalProperties.class)
public class DeteccionDeSinSenal {

    private final UltimasSenales senales;
    private final DeteccionDeAlertas deteccion;
    private final ReglasDeAlerta reglas;
    private final Clock reloj;

    public DeteccionDeSinSenal(
            UltimasSenales senales,
            DeteccionDeAlertas deteccion,
            ReglasDeAlerta reglas,
            Clock reloj) {
        this.senales = senales;
        this.deteccion = deteccion;
        this.reglas = reglas;
        this.reloj = reloj;
    }

    /**
     * Una pasada: vacío cuando terminó de registrar a todos los vehículos callados. El umbral es el
     * de la regla vigente para cada vehículo, así que una propia vale aunque la de fábrica esté
     * apagada.
     */
    public Mono<Void> barrer() {
        return Mono.defer(
                () -> {
                    OffsetDateTime ahora = OffsetDateTime.now(reloj);
                    return senales.deVehiculosOperativos()
                            .concatMap(senal -> revisar(senal, ahora))
                            .then();
                });
    }

    private Mono<Void> revisar(UltimaSenal senal, OffsetDateTime ahora) {
        return reglas.vigente(AlertType.NO_SIGNAL, senal.vehicleId())
                .filter(regla -> callado(regla, senal.ts(), ahora))
                .flatMap(
                        regla ->
                                deteccion.registrar(
                                        Candidata.de(senal.vehicleId(), AlertType.NO_SIGNAL)
                                                .conMotivo(motivo(regla, senal, ahora))));
    }

    /** Minutos sin señal, y dónde estaba la última vez que se supo de él. */
    private static MotivoDeAlerta motivo(
            ReglaDeAlerta regla, UltimaSenal senal, OffsetDateTime ahora) {
        int umbral = Objects.requireNonNull(regla.sinSenalS());
        return MotivoDeAlerta.en(new PuntoGeo(senal.lat(), senal.lon()))
                .conMedida(
                        MotivoDeAlerta.minutos(Duration.between(senal.ts(), ahora)),
                        MotivoDeAlerta.minutos(Duration.ofSeconds(umbral)));
    }

    private static boolean callado(
            ReglaDeAlerta regla, OffsetDateTime ultima, OffsetDateTime ahora) {
        Integer segundos = regla.sinSenalS();
        return regla.enabled() && segundos != null && ultima.isBefore(ahora.minusSeconds(segundos));
    }
}
