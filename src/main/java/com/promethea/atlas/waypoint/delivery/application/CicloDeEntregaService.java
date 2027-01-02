package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryNotConfirmableException;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryNotFoundException;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryOutsideDestinationException;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import com.promethea.atlas.waypoint.delivery.domain.FailureReason;
import com.promethea.atlas.waypoint.delivery.domain.PackageManagedByWorkdayException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Caso de uso de P13: mueve la entrega por su máquina de estados. PENDING pasa a IN_TRANSIT al
 * salir del origen después de haber estado en él, IN_TRANSIT a DELAYED al vencer la ventana, y la
 * confirmación del despachador la lleva a DELIVERED, y solo ella (G-WPT-025); si en cambio registra
 * que no se entregó, a NOT_DELIVERED. Cada transición es un UPDATE condicional al estado previo: si
 * otra se adelantó, no se escribe nada (409 si la pidió una persona, se omite en el resto). {@link
 * #alLlegarPosicion} lo llama la ingesta de telemetría con cada posición aceptada (G-WPT-019) y
 * {@link #marcarVencidas} el barrido programado (G-WPT-024).
 */
@Service
public class CicloDeEntregaService {

    private static final Set<DeliveryStatus> EN_CURSO =
            Set.of(DeliveryStatus.IN_TRANSIT, DeliveryStatus.DELAYED);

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

    /**
     * Una posición nueva puede significar que el vehículo llegó al origen de una entrega pendiente
     * o que ya salió de él. Se evalúan todas las pendientes sueltas (G-WPT-032), de a una y en el
     * orden de {@code planned_start}. Los paquetes no: salen con su jornada, y si no, el lunes
     * saldrían los de toda la semana.
     */
    public Mono<Void> alLlegarPosicion(PosicionDeVehiculo posicion) {
        return entregas.activasDelVehiculo(posicion.vehicleId())
                .filter(entrega -> entrega.status() == DeliveryStatus.PENDING)
                .concatMap(entrega -> evaluarOrigen(entrega, posicion))
                .then();
    }

    /** Dentro del radio del origen es una llegada; fuera, puede ser la salida. */
    private Mono<Boolean> evaluarOrigen(Delivery entrega, PosicionDeVehiculo posicion) {
        return puntos.buscarPorId(entrega.originLocationId())
                .flatMap(
                        origen ->
                                origen.contiene(posicion.lat(), posicion.lon())
                                        ? anotarLlegada(entrega, posicion)
                                        : salir(entrega, posicion));
    }

    /** Solo la primera vez, y sin evento: el estado no cambia. */
    private Mono<Boolean> anotarLlegada(Delivery entrega, PosicionDeVehiculo posicion) {
        if (entrega.originArrivedAt() != null) {
            return Mono.empty();
        }
        return entregas.registrarLlegadaAlOrigen(
                Objects.requireNonNull(entrega.id()), posicion.vehicleId(), posicion.ts());
    }

    /** Pasa a IN_TRANSIT solo si el vehículo había estado antes en el origen. */
    private Mono<Boolean> salir(Delivery entrega, PosicionDeVehiculo posicion) {
        if (!entrega.estuvoEnElOrigenAntesDe(posicion.ts())) {
            return Mono.empty();
        }
        return cambios.transicionar(
                entrega.enTransito(posicion.ts()), Set.of(DeliveryStatus.PENDING));
    }

    /** Pasa a DELAYED las IN_TRANSIT vencidas y avisa; devuelve las que cambiaron. */
    public Flux<Delivery> marcarVencidas() {
        OffsetDateTime ahora = OffsetDateTime.now(reloj);
        return entregas.vencidasSinEntregar(ahora)
                .filter(entrega -> entrega.status() == DeliveryStatus.IN_TRANSIT)
                .concatMap(
                        entrega ->
                                cambios.transicionar(
                                                entrega.retrasada(),
                                                Set.of(DeliveryStatus.IN_TRANSIT))
                                        .filter(cambio -> cambio)
                                        .map(cambio -> entrega.retrasada())
                                        .flatMap(
                                                guardada ->
                                                        alertas.retrasada(guardada)
                                                                .thenReturn(guardada)));
    }

    /** Confirma la entrega si el vehículo está dentro del radio del destino. */
    public Mono<Delivery> confirmar(UUID deliveryId) {
        return suelta(deliveryId)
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
                                                    cerrar(
                                                            entrega.entregada(
                                                                    OffsetDateTime.now(reloj)),
                                                            DeliveryNotConfirmableException::new));
                        });
    }

    /**
     * Registra que la entrega en curso no se pudo hacer. No exige estar cerca del destino: un
     * motivo como la dirección equivocada se descubre fuera de su radio.
     */
    public Mono<Delivery> noEntregar(UUID deliveryId, FailureReason motivo) {
        return suelta(deliveryId)
                .flatMap(
                        entrega ->
                                entrega.status().enCurso()
                                        ? cerrar(
                                                entrega.noEntregada(motivo),
                                                DeliveryNotConfirmableException::alNoEntregar)
                                        : Mono.error(
                                                DeliveryNotConfirmableException.alNoEntregar(
                                                        deliveryId, entrega.status())));
    }

    /** La entrega a cerrar. El resultado de un paquete no se registra por aquí. */
    private Mono<Delivery> suelta(UUID deliveryId) {
        return entregas.buscarPorId(deliveryId)
                .switchIfEmpty(Mono.error(() -> new DeliveryNotFoundException(deliveryId)))
                .filter(entrega -> !entrega.esPaquete())
                .switchIfEmpty(Mono.error(() -> new PackageManagedByWorkdayException(deliveryId)));
    }

    /** Escribe el estado final solo si la entrega sigue en curso; si no, otra petición ganó. */
    private Mono<Delivery> cerrar(
            Delivery cerrada,
            BiFunction<UUID, DeliveryStatus, DeliveryNotConfirmableException> rechazo) {
        UUID id = Objects.requireNonNull(cerrada.id());
        return cambios.transicionar(cerrada, EN_CURSO)
                .filter(cambio -> cambio)
                .map(cambio -> cerrada)
                .switchIfEmpty(
                        Mono.defer(
                                () ->
                                        entregas.buscarPorId(id)
                                                .flatMap(
                                                        actual ->
                                                                Mono.<Delivery>error(
                                                                        rechazo.apply(
                                                                                id,
                                                                                actual
                                                                                        .status())))));
    }
}
