package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.alert.application.DeteccionDeAlertas;
import com.promethea.atlas.waypoint.alert.application.LimiteEnPunto;
import com.promethea.atlas.waypoint.alert.application.PosicionEvaluada;
import com.promethea.atlas.waypoint.delivery.application.CicloDeEntregaService;
import com.promethea.atlas.waypoint.delivery.application.PosicionDeVehiculo;
import com.promethea.atlas.waypoint.telemetry.domain.EventoDeFlota;
import com.promethea.atlas.waypoint.telemetry.domain.Position;
import com.promethea.atlas.waypoint.telemetry.domain.TipoDeEventoDeFlota;
import com.promethea.atlas.waypoint.telemetry.domain.VehiculoDesconocidoException;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class IngestaDeTelemetria {

    private static final Logger log = LoggerFactory.getLogger(IngestaDeTelemetria.class);

    private final FlotaConocida flota;
    private final HistorialDePosiciones historial;
    private final UltimasPosiciones cache;
    private final EventosDeFlota eventos;
    private final DeteccionDeAlertas alertas;
    private final CicloDeEntregaService entregas;
    private final LimitesDePosiciones limites;

    public IngestaDeTelemetria(
            FlotaConocida flota,
            HistorialDePosiciones historial,
            UltimasPosiciones cache,
            EventosDeFlota eventos,
            DeteccionDeAlertas alertas,
            CicloDeEntregaService entregas,
            LimitesDePosiciones limites) {
        this.flota = flota;
        this.historial = historial;
        this.cache = cache;
        this.eventos = eventos;
        this.alertas = alertas;
        this.entregas = entregas;
        this.limites = limites;
    }

    public Mono<ResultadoDeIngesta> ingerir(Position position) {
        return flota.existe(position.vehicleId())
                .filter(existe -> existe)
                .switchIfEmpty(
                        Mono.error(() -> new VehiculoDesconocidoException(position.vehicleId())))
                .flatMap(existe -> historial.guardar(position))
                .flatMap(
                        nueva ->
                                nueva
                                        ? alDia(position)
                                                .then(detectarAlertas(position))
                                                .then(avisarALasEntregas(position))
                                                .thenReturn(ResultadoDeIngesta.ACEPTADA)
                                        : Mono.just(ResultadoDeIngesta.DUPLICADA));
    }

    /**
     * Lleva una posición nueva del histórico a Redis y, si es la más reciente del vehículo, al
     * stream. Una más vieja se queda solo en el histórico (G-WPT-019).
     */
    private Mono<Void> alDia(Position position) {
        return cache.guardarSiEsMasNueva(UltimaPosicion.desde(position))
                .filter(masNueva -> masNueva)
                .flatMap(
                        masNueva ->
                                limites.de(position.vehicleId(), position.lat(), position.lon()))
                .doOnNext(
                        limite ->
                                eventos.publicar(
                                        EventoDeFlota.nuevo(
                                                TipoDeEventoDeFlota.POSICION,
                                                position.vehicleId(),
                                                datos(position, limite))))
                .then();
    }

    /**
     * Pasa la posición aceptada por las reglas de alerta (P14). Un fallo de la detección se anota y
     * no tumba la ingesta: la posición ya está guardada y reintentarla sería un duplicado.
     *
     * <p>Sin decidir G-WPT-046: la política de fallo de las dependencias fuera de la ingesta.
     */
    private Mono<Void> detectarAlertas(Position position) {
        PosicionEvaluada evaluada =
                new PosicionEvaluada(
                        position.vehicleId(),
                        position.ts(),
                        position.lat().doubleValue(),
                        position.lon().doubleValue(),
                        position.speedKmh() == null ? null : position.speedKmh().doubleValue());
        return alertas.evaluar(evaluada)
                .onErrorResume(
                        error -> {
                            log.warn(
                                    "La detección de alertas falló para {}",
                                    position.vehicleId(),
                                    error);
                            return Mono.empty();
                        });
    }

    /**
     * Avisa la posición aceptada al ciclo de la entrega (P13, G-WPT-019): puede sacarla de PENDING.
     * Como con las alertas, un fallo se anota y no tumba la ingesta.
     */
    private Mono<Void> avisarALasEntregas(Position position) {
        return entregas.alLlegarPosicion(
                        new PosicionDeVehiculo(
                                position.vehicleId(),
                                position.ts(),
                                position.lat().doubleValue(),
                                position.lon().doubleValue()))
                .onErrorResume(
                        error -> {
                            log.warn(
                                    "El ciclo de la entrega falló para {}",
                                    position.vehicleId(),
                                    error);
                            return Mono.empty();
                        });
    }

    private static Map<String, Object> datos(Position position, LimiteEnPunto limite) {
        var datos = new HashMap<String, Object>();
        datos.put("ts", position.ts().toString());
        datos.put("lat", position.lat());
        datos.put("lon", position.lon());
        if (position.speedKmh() != null) {
            datos.put("speedKmh", position.speedKmh());
        }
        if (position.headingDeg() != null) {
            datos.put("headingDeg", position.headingDeg());
        }
        if (limite.limiteKmh() != null) {
            datos.put("speedLimitKmh", limite.limiteKmh());
        }
        if (limite.zonaDelLimite() != null) {
            datos.put("speedLimitZone", limite.zonaDelLimite());
        }
        return datos;
    }
}
