package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.kpi.application.KilometrosRecorridos;
import com.promethea.atlas.waypoint.telemetry.domain.CortesDeSenal;
import com.promethea.atlas.waypoint.telemetry.domain.Position;
import com.promethea.atlas.waypoint.telemetry.domain.RangoDeRecorrido;
import com.promethea.atlas.waypoint.telemetry.domain.SimplificadorDeRecorrido;
import com.promethea.atlas.waypoint.telemetry.domain.VehiculoInexistenteException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Caso de uso de P12: el detalle, el recorrido y las alertas de un vehículo. Solo lee, y no mira
 * quién pide: la regla de la ruta ya decidió que puede leer (los tres roles ven lo mismo).
 */
@Service
public class DetalleDeVehiculoService {

    private final FichasDeVehiculos fichas;
    private final ConsultaDePosiciones posiciones;
    private final AlertasPorVehiculo alertas;
    private final LimitesDePosiciones limites;
    private final KilometrosRecorridos kilometros;
    private final DetalleProperties propiedades;
    private final Clock reloj;

    public DetalleDeVehiculoService(
            FichasDeVehiculos fichas,
            ConsultaDePosiciones posiciones,
            AlertasPorVehiculo alertas,
            LimitesDePosiciones limites,
            KilometrosRecorridos kilometros,
            DetalleProperties propiedades,
            Clock reloj) {
        this.fichas = fichas;
        this.posiciones = posiciones;
        this.alertas = alertas;
        this.limites = limites;
        this.kilometros = kilometros;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    /**
     * La ficha con la última posición. G-WPT-019: se lee del histórico, no de Redis, hasta que P09
     * escriba la clave.
     */
    public Mono<DetalleDeVehiculo> detalle(UUID vehicleId) {
        return existente(vehicleId)
                .flatMap(
                        ficha ->
                                posiciones
                                        .ultima(vehicleId)
                                        .flatMap(
                                                p ->
                                                        limites.de(vehicleId, p.lat(), p.lon())
                                                                .map(
                                                                        limite ->
                                                                                new DetalleDeVehiculo(
                                                                                        ficha, p,
                                                                                        limite)))
                                        .defaultIfEmpty(new DetalleDeVehiculo(ficha, null, null)));
    }

    /**
     * El recorrido del rango; sin rango, las últimas horas por defecto. Si hay más puntos que el
     * tope, los reduce con Douglas-Peucker (G-WPT-041).
     */
    public Mono<RecorridoDeVehiculo> recorrido(
            UUID vehicleId, @Nullable OffsetDateTime desde, @Nullable OffsetDateTime hasta) {
        return Mono.fromCallable(
                        () ->
                                RangoDeRecorrido.resolver(
                                        desde,
                                        hasta,
                                        OffsetDateTime.now(reloj)
                                                .withOffsetSameInstant(ZoneOffset.UTC),
                                        propiedades.rangoPorDefecto(),
                                        propiedades.rangoMaximo()))
                .flatMap(
                        rango ->
                                existente(vehicleId)
                                        .then(
                                                Mono.defer(
                                                        () ->
                                                                posiciones
                                                                        .recorrido(
                                                                                vehicleId,
                                                                                rango,
                                                                                Integer.MAX_VALUE)
                                                                        .collectList()))
                                        .map(puntos -> armar(vehicleId, rango, puntos)));
    }

    /** Las alertas del vehículo en esos estados, todas. */
    public Flux<AlertaDelVehiculo> alertas(UUID vehicleId, EstadosDeAlerta estados) {
        return existente(vehicleId).thenMany(alertas.delVehiculo(vehicleId, estados));
    }

    /** Una página de las mismas alertas, con su total. */
    public Mono<PagedResult<AlertaDelVehiculo>> alertas(
            UUID vehicleId, EstadosDeAlerta estados, PageParams pagina) {
        return existente(vehicleId)
                .then(
                        Mono.zip(
                                alertas.delVehiculo(vehicleId, estados, pagina).collectList(),
                                alertas.contar(vehicleId, estados),
                                (lista, total) ->
                                        new PagedResult<>(
                                                lista, pagina.page(), pagina.size(), total)));
    }

    private Mono<FichaDeVehiculo> existente(UUID vehicleId) {
        return fichas.buscar(vehicleId)
                .switchIfEmpty(Mono.error(() -> new VehiculoInexistenteException(vehicleId)));
    }

    private RecorridoDeVehiculo armar(
            UUID vehicleId, RangoDeRecorrido rango, List<Position> puntos) {
        Integer tope = propiedades.limiteDePuntos();
        List<Position> salida =
                tope == null
                        ? puntos
                        : SimplificadorDeRecorrido.reducir(
                                puntos, tope, propiedades.toleranciaMetros());
        return new RecorridoDeVehiculo(
                rango.desde(),
                rango.hasta(),
                salida,
                puntos.size(),
                salida.size() < puntos.size(),
                distanciaKm(vehicleId, puntos),
                CortesDeSenal.de(puntos));
    }

    /** Suma tramo por tramo: lo que se movió durante un corte no se sabe por dónde fue. */
    private double distanciaKm(UUID vehicleId, List<Position> puntos) {
        double km = 0;
        for (List<Position> tramo : CortesDeSenal.tramos(puntos)) {
            km +=
                    kilometros.deUnVehiculo(
                            vehicleId,
                            tramo.stream()
                                    .map(
                                            p ->
                                                    new KilometrosRecorridos.Lectura(
                                                            p.ts(),
                                                            p.lat().doubleValue(),
                                                            p.lon().doubleValue()))
                                    .toList());
        }
        return Math.round(km * 10) / 10d;
    }
}
