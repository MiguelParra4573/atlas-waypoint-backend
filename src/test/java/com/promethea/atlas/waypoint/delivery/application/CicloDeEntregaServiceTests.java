package com.promethea.atlas.waypoint.delivery.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryNotConfirmableException;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryOutsideDestinationException;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import com.promethea.atlas.waypoint.delivery.domain.FailureReason;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class CicloDeEntregaServiceTests {

    private static final Instant AHORA = Instant.parse("2026-12-15T12:00:00Z");
    private static final OffsetDateTime INICIO = OffsetDateTime.parse("2026-12-15T08:00:00Z");
    private static final double LAT_ORIGEN = 4.75;
    private static final double LAT_DESTINO = 4.84;
    private static final double LON = -74.05;

    private final UUID vehiculo = UUID.randomUUID();
    private final Location origen = punto(LAT_ORIGEN);
    private final Location destino = punto(LAT_DESTINO);

    private DeliveryStore entregas;
    private LocationStore puntos;
    private UltimaPosicion posiciones;
    private AlertasDeEntrega alertas;
    private DeliveryChangeNotifier notificador;
    private EstadoDelVehiculo vehiculos;
    private CicloDeEntregaService service;

    @BeforeEach
    void setUp() {
        entregas = mock(DeliveryStore.class);
        puntos = mock(LocationStore.class);
        posiciones = mock(UltimaPosicion.class);
        alertas = mock(AlertasDeEntrega.class);
        notificador = mock(DeliveryChangeNotifier.class);
        vehiculos = mock(EstadoDelVehiculo.class);
        when(vehiculos.activarSiLibre(any())).thenReturn(Mono.just(true));
        when(vehiculos.liberarSiActivo(any())).thenReturn(Mono.just(true));
        when(entregas.activasDelVehiculo(any())).thenReturn(Flux.empty());
        when(notificador.cambio(any())).thenReturn(Mono.empty());
        service =
                new CicloDeEntregaService(
                        entregas,
                        new CambiosDeEntrega(entregas, notificador, alertas, vehiculos),
                        puntos,
                        posiciones,
                        alertas,
                        Clock.fixed(AHORA, ZoneOffset.UTC));

        when(entregas.transicionar(any(), any())).thenReturn(Mono.just(true));
        when(entregas.registrarLlegadaAlOrigen(any(), any(), any())).thenReturn(Mono.just(true));
        when(alertas.retrasada(any())).thenReturn(Mono.empty());
        when(alertas.cerrada(any())).thenReturn(Mono.empty());
        when(puntos.buscarPorId(origen.id())).thenReturn(Mono.just(origen));
        when(puntos.buscarPorId(destino.id())).thenReturn(Mono.just(destino));
    }

    @Test
    void salirDelOrigenPasaAEnTransito() {
        Delivery pendiente = conLlegada(pendiente(INICIO));
        when(entregas.activasDelVehiculo(vehiculo)).thenReturn(Flux.just(pendiente));
        OffsetDateTime ts = INICIO.plusMinutes(5);

        StepVerifier.create(service.alLlegarPosicion(posicion(ts, LAT_ORIGEN + 0.009)))
                .verifyComplete();

        var captor = ArgumentCaptor.forClass(Delivery.class);
        verify(entregas).transicionar(captor.capture(), any());
        assertThat(captor.getValue().status()).isEqualTo(DeliveryStatus.IN_TRANSIT);
        assertThat(captor.getValue().actualDepartureAt()).isEqualTo(ts);
    }

    @Test
    void dentroDelOrigenSigueEnPending() {
        when(entregas.activasDelVehiculo(vehiculo)).thenReturn(Flux.just(pendiente(INICIO)));

        StepVerifier.create(service.alLlegarPosicion(posicion(INICIO, LAT_ORIGEN + 0.00045)))
                .verifyComplete();

        verify(entregas, never()).transicionar(any(), any());
    }

    @Test
    void entrarAlOrigenAnotaLaLlegadaSinCambiarElEstado() {
        Delivery pendiente = pendiente(INICIO);
        when(entregas.activasDelVehiculo(vehiculo)).thenReturn(Flux.just(pendiente));
        OffsetDateTime ts = INICIO.plusMinutes(5);

        StepVerifier.create(service.alLlegarPosicion(posicion(ts, LAT_ORIGEN))).verifyComplete();

        verify(entregas).registrarLlegadaAlOrigen(pendiente.id(), vehiculo, ts);
        verify(entregas, never()).transicionar(any(), any());
        verify(notificador, never()).cambio(any());
    }

    @Test
    void seguirEnElOrigenNoReescribeLaLlegada() {
        when(entregas.activasDelVehiculo(vehiculo))
                .thenReturn(Flux.just(conLlegada(pendiente(INICIO))));

        StepVerifier.create(service.alLlegarPosicion(posicion(INICIO.plusMinutes(5), LAT_ORIGEN)))
                .verifyComplete();

        verify(entregas, never()).registrarLlegadaAlOrigen(any(), any(), any());
        verify(entregas, never()).transicionar(any(), any());
    }

    @Test
    void estarFueraSinHaberEstadoEnElOrigenNoEsSalir() {
        when(entregas.activasDelVehiculo(vehiculo)).thenReturn(Flux.just(pendiente(INICIO)));

        StepVerifier.create(service.alLlegarPosicion(fueraDelOrigen())).verifyComplete();

        verify(entregas, never()).registrarLlegadaAlOrigen(any(), any(), any());
        verify(entregas, never()).transicionar(any(), any());
    }

    @Test
    void unaPosicionNoPosteriorALaLlegadaNoEsSalida() {
        when(entregas.activasDelVehiculo(vehiculo))
                .thenReturn(Flux.just(conLlegada(pendiente(INICIO))));

        for (OffsetDateTime ts : List.of(INICIO.minusMinutes(1), INICIO)) {
            StepVerifier.create(service.alLlegarPosicion(posicion(ts, LAT_ORIGEN + 0.009)))
                    .verifyComplete();
        }

        verify(entregas, never()).transicionar(any(), any());
    }

    @Test
    void desdeBodegaNorteNoSaleLaEntregaDeBodegaSur() {
        Delivery deNorte = pendiente(INICIO);
        Delivery deSur = pendiente(otroOrigen(), INICIO.plusHours(7));
        when(entregas.activasDelVehiculo(vehiculo)).thenReturn(Flux.just(deNorte, deSur));

        StepVerifier.create(service.alLlegarPosicion(posicion(INICIO, LAT_ORIGEN)))
                .verifyComplete();

        verify(entregas).registrarLlegadaAlOrigen(deNorte.id(), vehiculo, INICIO);
        verify(entregas, never()).registrarLlegadaAlOrigen(eq(deSur.id()), any(), any());
        verify(entregas, never()).transicionar(any(), any());

        when(entregas.activasDelVehiculo(vehiculo))
                .thenReturn(Flux.just(conLlegada(deNorte), deSur));
        StepVerifier.create(service.alLlegarPosicion(fueraDelOrigen())).verifyComplete();

        assertThat(transicionadas(1)).extracting(Delivery::id).containsExactly(deNorte.id());
    }

    @Test
    void reasignadaTieneQuePasarDeNuevoPorElOrigen() {
        Delivery reasignada =
                conLlegada(pendiente(INICIO).asignadaA(UUID.randomUUID())).asignadaA(vehiculo);
        when(entregas.activasDelVehiculo(vehiculo)).thenReturn(Flux.just(reasignada));

        StepVerifier.create(service.alLlegarPosicion(fueraDelOrigen())).verifyComplete();

        verify(entregas, never()).transicionar(any(), any());
    }

    @Test
    void unaSegundaPosicionNoReescribeLaSalida() {
        Delivery enTransito = pendiente(INICIO).enTransito(INICIO.plusMinutes(5));
        when(entregas.activasDelVehiculo(vehiculo)).thenReturn(Flux.just(enTransito));

        StepVerifier.create(service.alLlegarPosicion(posicion(INICIO.plusHours(1), LAT_DESTINO)))
                .verifyComplete();

        verify(entregas, never()).transicionar(any(), any());
    }

    @Test
    void vehiculoSinEntregaNoHaceNada() {
        when(entregas.activasDelVehiculo(vehiculo)).thenReturn(Flux.empty());

        StepVerifier.create(service.alLlegarPosicion(posicion(INICIO, LAT_DESTINO)))
                .verifyComplete();

        verify(entregas, never()).transicionar(any(), any());
    }

    @Test
    void dosPendientesConElOrigenAtrasAvanzanLasDosEnOrden() {
        Delivery antigua = conLlegada(pendiente(INICIO));
        Delivery nueva = conLlegada(pendiente(otroOrigen(), INICIO.plusHours(3)));
        when(entregas.activasDelVehiculo(vehiculo)).thenReturn(Flux.just(antigua, nueva));

        StepVerifier.create(service.alLlegarPosicion(fueraDelOrigen())).verifyComplete();

        assertThat(transicionadas(2))
                .extracting(Delivery::id)
                .containsExactly(antigua.id(), nueva.id());
    }

    @Test
    void unaEnTransitoPrimeroNoImpideAvanzarLaPendienteSiguiente() {
        Delivery enTransito = pendiente(INICIO).enTransito(INICIO);
        Delivery siguiente = conLlegada(pendiente(INICIO.plusHours(3)));
        when(entregas.activasDelVehiculo(vehiculo)).thenReturn(Flux.just(enTransito, siguiente));

        StepVerifier.create(service.alLlegarPosicion(fueraDelOrigen())).verifyComplete();

        assertThat(transicionadas(1)).extracting(Delivery::id).containsExactly(siguiente.id());
    }

    @Test
    void unaPendienteDentroDeSuOrigenNoBloqueaLaSiguiente() {
        Delivery enOrigen = conLlegada(pendiente(INICIO));
        Delivery siguiente = conLlegada(pendiente(otroOrigen(), INICIO.plusHours(3)));
        when(entregas.activasDelVehiculo(vehiculo)).thenReturn(Flux.just(enOrigen, siguiente));

        StepVerifier.create(service.alLlegarPosicion(posicion(INICIO.plusMinutes(5), LAT_ORIGEN)))
                .verifyComplete();

        assertThat(transicionadas(1)).extracting(Delivery::id).containsExactly(siguiente.id());
    }

    @Test
    void perderUnaTransicionNoCortaLasSiguientes() {
        Delivery perdida = conLlegada(pendiente(INICIO));
        Delivery siguiente = conLlegada(pendiente(INICIO.plusHours(3)));
        when(entregas.activasDelVehiculo(vehiculo)).thenReturn(Flux.just(perdida, siguiente));
        when(entregas.transicionar(any(), any()))
                .thenReturn(Mono.just(false))
                .thenReturn(Mono.just(true));

        StepVerifier.create(service.alLlegarPosicion(fueraDelOrigen())).verifyComplete();

        assertThat(transicionadas(2))
                .extracting(Delivery::id)
                .containsExactly(perdida.id(), siguiente.id());
        var eventos = ArgumentCaptor.forClass(Delivery.class);
        verify(notificador).cambio(eventos.capture());
        assertThat(eventos.getValue().id()).isEqualTo(siguiente.id());
    }

    @Test
    void vencidaEnTransitoPasaADelayedYAvisa() {
        Delivery vencida = pendiente(INICIO).enTransito(INICIO);
        when(entregas.vencidasSinEntregar(OffsetDateTime.ofInstant(AHORA, ZoneOffset.UTC)))
                .thenReturn(Flux.just(vencida));

        StepVerifier.create(service.marcarVencidas())
                .assertNext(e -> assertThat(e.status()).isEqualTo(DeliveryStatus.DELAYED))
                .verifyComplete();

        verify(alertas).retrasada(any());
    }

    @Test
    void cadaCambioDeEstadoRegistraSuEvento() {
        Delivery vencida = pendiente(INICIO).enTransito(INICIO);
        when(entregas.vencidasSinEntregar(any())).thenReturn(Flux.just(vencida));

        StepVerifier.create(service.marcarVencidas()).expectNextCount(1).verifyComplete();

        var captor = ArgumentCaptor.forClass(Delivery.class);
        verify(notificador).cambio(captor.capture());
        assertThat(captor.getValue().status()).isEqualTo(DeliveryStatus.DELAYED);
    }

    @Test
    void siLaTransicionPierdeLaCarreraNoHayEvento() {
        Delivery vencida = pendiente(INICIO).enTransito(INICIO);
        when(entregas.vencidasSinEntregar(any())).thenReturn(Flux.just(vencida));
        when(entregas.transicionar(any(), any())).thenReturn(Mono.just(false));

        StepVerifier.create(service.marcarVencidas()).verifyComplete();

        verify(notificador, never()).cambio(any());
        verify(alertas, never()).retrasada(any());
    }

    @Test
    void siElEventoFallaElCambioFalla() {
        Delivery vencida = pendiente(INICIO).enTransito(INICIO);
        when(entregas.vencidasSinEntregar(any())).thenReturn(Flux.just(vencida));
        when(notificador.cambio(any())).thenReturn(Mono.error(new IllegalStateException("outbox")));

        StepVerifier.create(service.marcarVencidas())
                .expectError(IllegalStateException.class)
                .verify();

        verify(alertas, never()).retrasada(any());
    }

    @Test
    void vencidaPendienteNoCambia() {
        when(entregas.vencidasSinEntregar(any())).thenReturn(Flux.just(pendiente(INICIO)));

        StepVerifier.create(service.marcarVencidas()).verifyComplete();

        verify(entregas, never()).transicionar(any(), any());
        verify(alertas, never()).retrasada(any());
    }

    @Test
    void salirDelOrigenActivaElVehiculoLibre() {
        when(entregas.activasDelVehiculo(vehiculo))
                .thenReturn(Flux.just(conLlegada(pendiente(INICIO))));

        StepVerifier.create(service.alLlegarPosicion(fueraDelOrigen())).verifyComplete();

        verify(vehiculos).activarSiLibre(vehiculo);
    }

    @Test
    void entregarConOtraEnCursoDejaElVehiculoActivo() {
        Delivery entrega = pendiente(INICIO).enTransito(INICIO);
        cuandoSeBusca(entrega);
        cuandoLaPosicionEs(LAT_DESTINO + 0.00045);
        Delivery otra = pendiente(INICIO).enTransito(INICIO).retrasada();
        when(entregas.activasDelVehiculo(vehiculo)).thenReturn(Flux.just(otra));

        StepVerifier.create(service.confirmar(entrega.id())).expectNextCount(1).verifyComplete();

        verify(vehiculos, never()).liberarSiActivo(any());
    }

    @Test
    void entregarLaUltimaLiberaElVehiculo() {
        Delivery entrega = pendiente(INICIO).enTransito(INICIO);
        cuandoSeBusca(entrega);
        cuandoLaPosicionEs(LAT_DESTINO + 0.00045);
        when(entregas.activasDelVehiculo(vehiculo))
                .thenReturn(Flux.just(pendiente(INICIO.plusHours(2))));

        StepVerifier.create(service.confirmar(entrega.id())).expectNextCount(1).verifyComplete();

        verify(vehiculos).liberarSiActivo(vehiculo);
    }

    @Test
    void retrasarNoTocaElVehiculo() {
        Delivery enTransito = pendiente(INICIO).enTransito(INICIO);
        when(entregas.vencidasSinEntregar(any())).thenReturn(Flux.just(enTransito));

        StepVerifier.create(service.marcarVencidas()).expectNextCount(1).verifyComplete();

        verify(vehiculos, never()).activarSiLibre(any());
        verify(vehiculos, never()).liberarSiActivo(any());
    }

    @Test
    void confirmarDentroDelRadioEntrega() {
        Delivery entrega = pendiente(INICIO).enTransito(INICIO);
        cuandoSeBusca(entrega);
        cuandoLaPosicionEs(LAT_DESTINO + 0.00045);
        when(entregas.activasDelVehiculo(vehiculo)).thenReturn(Flux.empty());

        StepVerifier.create(service.confirmar(entrega.id()))
                .assertNext(
                        e -> {
                            assertThat(e.status()).isEqualTo(DeliveryStatus.DELIVERED);
                            assertThat(e.actualArrivalAt().toInstant()).isEqualTo(AHORA);
                        })
                .verifyComplete();

        verify(alertas).cerrada(any());
    }

    @Test
    void confirmarRetrasadaQuedaFueraDeTiempo() {
        Delivery entrega = pendiente(INICIO).enTransito(INICIO).retrasada();
        cuandoSeBusca(entrega);
        cuandoLaPosicionEs(LAT_DESTINO);

        StepVerifier.create(service.confirmar(entrega.id()))
                .assertNext(
                        e -> {
                            assertThat(e.status()).isEqualTo(DeliveryStatus.DELIVERED);
                            assertThat(e.aTiempo()).isFalse();
                        })
                .verifyComplete();
    }

    @Test
    void confirmarFueraDelRadioFalla() {
        Delivery entrega = pendiente(INICIO).enTransito(INICIO);
        cuandoSeBusca(entrega);
        cuandoLaPosicionEs(LAT_DESTINO + 0.045);

        StepVerifier.create(service.confirmar(entrega.id()))
                .expectError(DeliveryOutsideDestinationException.class)
                .verify();

        verify(entregas, never()).transicionar(any(), any());
    }

    @Test
    void laSegundaConfirmacionSimultaneaFallaConConflicto() {
        Delivery entrega = pendiente(INICIO).enTransito(INICIO);
        cuandoSeBusca(entrega);
        cuandoLaPosicionEs(LAT_DESTINO);
        when(entregas.transicionar(
                        any(), eq(Set.of(DeliveryStatus.IN_TRANSIT, DeliveryStatus.DELAYED))))
                .thenReturn(Mono.just(true))
                .thenReturn(Mono.just(false));

        StepVerifier.create(service.confirmar(entrega.id()))
                .assertNext(e -> assertThat(e.status()).isEqualTo(DeliveryStatus.DELIVERED))
                .verifyComplete();
        when(entregas.buscarPorId(entrega.id()))
                .thenReturn(Mono.just(entrega.entregada(INICIO.plusHours(1))));
        StepVerifier.create(service.confirmar(entrega.id()))
                .expectError(DeliveryNotConfirmableException.class)
                .verify();
    }

    @Test
    void siOtraTransicionSeAdelantoElBarridoNoAvisa() {
        Delivery vencida = pendiente(INICIO).enTransito(INICIO);
        when(entregas.vencidasSinEntregar(any())).thenReturn(Flux.just(vencida));
        when(entregas.transicionar(any(), any())).thenReturn(Mono.just(false));

        StepVerifier.create(service.marcarVencidas()).verifyComplete();

        verify(alertas, never()).retrasada(any());
    }

    @Test
    void siOtraPosicionYaLaSacoDePendingNoFalla() {
        when(entregas.activasDelVehiculo(vehiculo))
                .thenReturn(Flux.just(conLlegada(pendiente(INICIO))));
        when(entregas.transicionar(any(), any())).thenReturn(Mono.just(false));

        StepVerifier.create(service.alLlegarPosicion(fueraDelOrigen())).verifyComplete();
    }

    @Test
    void confirmarSinPosicionFalla() {
        Delivery entrega = pendiente(INICIO).enTransito(INICIO);
        cuandoSeBusca(entrega);
        when(posiciones.de(vehiculo)).thenReturn(Mono.empty());

        StepVerifier.create(service.confirmar(entrega.id()))
                .expectError(DeliveryOutsideDestinationException.class)
                .verify();
    }

    @Test
    void confirmarUnaEntregadaFalla() {
        Delivery entregada = pendiente(INICIO).enTransito(INICIO).entregada(INICIO.plusHours(1));
        Delivery pendiente = pendiente(INICIO);
        cuandoSeBusca(entregada);
        cuandoSeBusca(pendiente);

        StepVerifier.create(service.confirmar(entregada.id()))
                .expectError(DeliveryNotConfirmableException.class)
                .verify();
        StepVerifier.create(service.confirmar(pendiente.id()))
                .expectError(DeliveryNotConfirmableException.class)
                .verify();

        verify(entregas, never()).transicionar(any(), any());
    }

    @Test
    void noEntregarCierraSinMirarLaPosicionLiberaElVehiculoYCierraLaAlerta() {
        Delivery entrega = pendiente(INICIO).enTransito(INICIO).retrasada();
        cuandoSeBusca(entrega);

        StepVerifier.create(service.noEntregar(entrega.id(), FailureReason.WRONG_ADDRESS))
                .assertNext(
                        e -> {
                            assertThat(e.status()).isEqualTo(DeliveryStatus.NOT_DELIVERED);
                            assertThat(e.failureReason()).isEqualTo(FailureReason.WRONG_ADDRESS);
                            assertThat(e.actualArrivalAt()).isNull();
                        })
                .verifyComplete();

        verify(posiciones, never()).de(any());
        verify(notificador).cambio(any());
        verify(alertas).cerrada(any());
        verify(vehiculos).liberarSiActivo(vehiculo);
    }

    @Test
    void noEntregarConOtraEntregaEnCursoNoLiberaElVehiculo() {
        Delivery entrega = pendiente(INICIO).enTransito(INICIO);
        cuandoSeBusca(entrega);
        when(entregas.activasDelVehiculo(vehiculo))
                .thenReturn(Flux.just(pendiente(INICIO).enTransito(INICIO)));

        StepVerifier.create(service.noEntregar(entrega.id(), FailureReason.REJECTED))
                .expectNextCount(1)
                .verifyComplete();

        verify(vehiculos, never()).liberarSiActivo(any());
    }

    @Test
    void noEntregarLoQueNoEstaEnCursoFalla() {
        Delivery pendiente = pendiente(INICIO);
        Delivery noEntregada =
                pendiente(INICIO).enTransito(INICIO).noEntregada(FailureReason.DAMAGED);
        cuandoSeBusca(pendiente);
        cuandoSeBusca(noEntregada);

        StepVerifier.create(service.noEntregar(pendiente.id(), FailureReason.NO_TIME))
                .expectError(DeliveryNotConfirmableException.class)
                .verify();
        StepVerifier.create(service.noEntregar(noEntregada.id(), FailureReason.NO_TIME))
                .expectError(DeliveryNotConfirmableException.class)
                .verify();

        verify(entregas, never()).transicionar(any(), any());
    }

    private List<Delivery> transicionadas(int veces) {
        var captor = ArgumentCaptor.forClass(Delivery.class);
        verify(entregas, times(veces)).transicionar(captor.capture(), any());
        return captor.getAllValues();
    }

    /** Un segundo origen, a unos 2 km al sur del primero. */
    private Location otroOrigen() {
        Location otro = punto(LAT_ORIGEN - 0.018);
        when(puntos.buscarPorId(otro.id())).thenReturn(Mono.just(otro));
        return otro;
    }

    private PosicionDeVehiculo fueraDelOrigen() {
        return posicion(INICIO.plusMinutes(10), LAT_ORIGEN + 0.009);
    }

    /**
     * La fila tal como queda después de que su vehículo pasó por el origen a las {@code INICIO}.
     */
    private static Delivery conLlegada(Delivery e) {
        return new Delivery(
                e.id(),
                e.vehicleId(),
                e.originLocationId(),
                e.destinationLocationId(),
                e.plannedStart(),
                e.plannedEnd(),
                e.cargoKg(),
                e.status(),
                e.failureReason(),
                e.actualDepartureAt(),
                e.actualArrivalAt(),
                INICIO,
                e.packageCode(),
                e.createdAt(),
                e.createdBy(),
                e.updatedBy(),
                e.updatedAt());
    }

    private void cuandoSeBusca(Delivery entrega) {
        when(entregas.buscarPorId(entrega.id())).thenReturn(Mono.just(entrega));
    }

    private void cuandoLaPosicionEs(double lat) {
        when(posiciones.de(vehiculo)).thenReturn(Mono.just(posicion(INICIO, lat)));
    }

    private PosicionDeVehiculo posicion(OffsetDateTime ts, double lat) {
        return new PosicionDeVehiculo(vehiculo, ts, lat, LON);
    }

    private Delivery pendiente(OffsetDateTime inicio) {
        return pendiente(origen, inicio);
    }

    private Delivery pendiente(Location desde, OffsetDateTime inicio) {
        Delivery base =
                Delivery.nueva(desde.id(), destino.id(), inicio, inicio.plusHours(2))
                        .asignadaA(vehiculo);
        return new Delivery(
                UUID.randomUUID(),
                base.vehicleId(),
                base.originLocationId(),
                base.destinationLocationId(),
                base.plannedStart(),
                base.plannedEnd(),
                base.cargoKg(),
                base.status(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
    }

    private static Location punto(double lat) {
        return new Location(
                UUID.randomUUID(),
                "Punto " + lat,
                BigDecimal.valueOf(lat),
                BigDecimal.valueOf(LON),
                150,
                true,
                true);
    }
}
