package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryNotConfirmableException;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryNotFoundException;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryOutsideDestinationException;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Caso de uso de P13: mueve la entrega por su máquina de estados. PENDING pasa a IN_TRANSIT al
 * salir del origen, IN_TRANSIT a DELAYED al vencer la ventana, y la confirmación del despachador la
 * lleva a DELIVERED. Quién llama a {@link #alLlegarPosicion} y {@link #marcarVencidas} queda sin
 * decidir (G-WPT-019, G-WPT-024).
 */
@Service
public class CicloDeEntregaService {

    private final DeliveryStore entregas;
    private final CambiosDeEntrega cambios;
    private final LocationStore puntos;
    private final UltimaPosicion posiciones;
    private final AlertasDeEntrega alertas;
    private final Clock reloj;

    public CicloDeEntregaService(
            DeliveryStore entregas,
            CambiosDeEntrega cambios,
            LocationStore puntos,
            UltimaPosicion posiciones,
            AlertasDeEntrega alertas,
            Clock reloj) {
        this.entregas = entregas;
        this.cambios = cambios;
        this.puntos = puntos;
        this.posiciones = posiciones;
        this.alertas = alertas;
        this.reloj = reloj;
    }

    /** Una posición nueva puede significar que la entrega pendiente del vehículo ya salió. */
    public Mono<Void> alLlegarPosicion(PosicionDeVehiculo posicion) {
        return entregas.activasDelVehiculo(posicion.vehicleId())
                .next()
                .filter(entrega -> entrega.status() == DeliveryStatus.PENDING)
                .flatMap(
                        entrega ->
                                puntos.buscarPorId(entrega.originLocationId())
                                        .filter(
                                                origen ->
                                                        !origen.contiene(
                                                                posicion.lat(), posicion.lon()))
                                        .flatMap(
                                                origen ->
                                                        cambios.guardar(
                                                                entrega.enTransito(posicion.ts()))))
                .then();
    }

    /** Pasa a DELAYED las IN_TRANSIT vencidas y avisa; devuelve las que cambiaron. */
    public Flux<Delivery> marcarVencidas() {
        OffsetDateTime ahora = OffsetDateTime.now(reloj);
        return entregas.vencidasSinEntregar(ahora)
                .filter(entrega -> entrega.status() == DeliveryStatus.IN_TRANSIT)
                .concatMap(
                        entrega ->
                                cambios.guardar(entrega.retrasada())
                                        .flatMap(
                                                guardada ->
                                                        alertas.retrasada(guardada)
                                                                .thenReturn(guardada)));
    }

    /** Confirma la entrega si el vehículo está dentro del radio del destino. */
    public Mono<Delivery> confirmar(UUID deliveryId) {
        return entregas.buscarPorId(deliveryId)
                .switchIfEmpty(Mono.error(() -> new DeliveryNotFoundException(deliveryId)))
                .flatMap(
                        entrega -> {
                            if (!entrega.status().enCurso()) {
                                return Mono.error(
                                        new DeliveryNotConfirmableException(
                                                deliveryId, entrega.status()));
                            }
                            return posiciones
                                    .de(Objects.requireNonNull(entrega.vehicleId()))
                                    .flatMap(
                                            posicion ->
                                                    puntos.buscarPorId(
                                                                    entrega.destinationLocationId())
                                                            .filter(
                                                                    destino ->
                                                                            destino.contiene(
                                                                                    posicion.lat(),
                                                                                    posicion
                                                                                            .lon())))
                                    .switchIfEmpty(
                                            Mono.error(
                                                    () ->
                                                            new DeliveryOutsideDestinationException(
                                                                    deliveryId)))
                                    .flatMap(
                                            destino ->
                                                    cambios.guardar(
                                                            entrega.entregada(
                                                                    OffsetDateTime.now(reloj))));
                        });
    }
}
