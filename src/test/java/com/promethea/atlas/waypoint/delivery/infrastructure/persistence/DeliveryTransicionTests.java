package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.delivery.application.CicloDeEntregaService;
import com.promethea.atlas.waypoint.delivery.application.PosicionDeVehiculo;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRow;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

/** El UPDATE condicional de las transiciones de la entrega (P13): solo una gana. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class DeliveryTransicionTests {

    private static final Set<DeliveryStatus> EN_CURSO =
            Set.of(DeliveryStatus.IN_TRANSIT, DeliveryStatus.DELAYED);

    @Autowired DatabaseCleaner limpiador;

    @Autowired DeliveryRepository entregas;

    @Autowired LocationRepository ubicaciones;

    @Autowired VehicleRepository vehiculos;

    @Autowired CicloDeEntregaService ciclo;

    @Autowired ListadoDeEntregas listado;

    DeliveryStoreAdapter store;
    UUID vehiculoId;
    Delivery entrega;
    OffsetDateTime ahora;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        store = new DeliveryStoreAdapter(entregas, listado);
        VehicleRow vehiculo = vehiculos.save(VehicleRows.nueva("TRN001", "TRUCK", 5000)).block();
        Location origen =
                ubicaciones
                        .save(
                                Location.nueva(
                                        "Origen",
                                        new BigDecimal("4.750000"),
                                        new BigDecimal("-74.050000"),
                                        150))
                        .block();
        Location destino =
                ubicaciones
                        .save(
                                Location.nueva(
                                        "Destino",
                                        new BigDecimal("4.580000"),
                                        new BigDecimal("-74.120000"),
                                        80))
                        .block();
        vehiculoId = vehiculo.id();
        ahora = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS);
        entrega =
                entregas.save(
                                Delivery.nueva(origen.id(), destino.id(), ahora, ahora.plusHours(2))
                                        .asignadaA(vehiculo.id()))
                        .block();
    }

    @Test
    void laTransicionDesdeElEstadoPrevioEscribe() {
        Delivery enTransito = entrega.enTransito(ahora.plusMinutes(5));

        StepVerifier.create(store.transicionar(enTransito, Set.of(DeliveryStatus.PENDING)))
                .expectNext(true)
                .verifyComplete();

        Delivery guardada = entregas.findById(entrega.id()).block();
        assertThat(guardada.status()).isEqualTo(DeliveryStatus.IN_TRANSIT);
        assertThat(guardada.actualDepartureAt()).isNotNull();
    }

    @Test
    void sinElEstadoPrevioNoEscribeNada() {
        Delivery entregada = entrega.entregada(ahora.plusHours(1));

        StepVerifier.create(store.transicionar(entregada, EN_CURSO))
                .expectNext(false)
                .verifyComplete();

        Delivery guardada = entregas.findById(entrega.id()).block();
        assertThat(guardada.status()).isEqualTo(DeliveryStatus.PENDING);
        assertThat(guardada.actualArrivalAt()).isNull();
    }

    @Test
    void laLlegadaAlOrigenSeAnotaUnaSolaVezSinCambiarElEstado() {
        StepVerifier.create(store.registrarLlegadaAlOrigen(entrega.id(), vehiculoId, ahora))
                .expectNext(true)
                .verifyComplete();
        StepVerifier.create(
                        store.registrarLlegadaAlOrigen(
                                entrega.id(), vehiculoId, ahora.plusMinutes(1)))
                .expectNext(false)
                .verifyComplete();

        Delivery guardada = entregas.findById(entrega.id()).block();
        assertThat(guardada.originArrivedAt().toInstant()).isEqualTo(ahora.toInstant());
        assertThat(guardada.status()).isEqualTo(DeliveryStatus.PENDING);
    }

    @Test
    void noSeAnotaLaLlegadaDeOtroVehiculo() {
        StepVerifier.create(store.registrarLlegadaAlOrigen(entrega.id(), UUID.randomUUID(), ahora))
                .expectNext(false)
                .verifyComplete();

        assertThat(entregas.findById(entrega.id()).block().originArrivedAt()).isNull();
    }

    @Test
    void noSeAnotaLaLlegadaDeUnaEntregaQueYaSalio() {
        entregas.save(entrega.enTransito(ahora)).block();

        StepVerifier.create(store.registrarLlegadaAlOrigen(entrega.id(), vehiculoId, ahora))
                .expectNext(false)
                .verifyComplete();

        assertThat(entregas.findById(entrega.id()).block().originArrivedAt()).isNull();
    }

    @Test
    void reasignarAOtroVehiculoBorraLaLlegadaGuardada() {
        store.registrarLlegadaAlOrigen(entrega.id(), vehiculoId, ahora).block();
        VehicleRow otro = vehiculos.save(VehicleRows.nueva("TRN002", "TRUCK", 5000)).block();
        Delivery guardada = entregas.findById(entrega.id()).block();

        store.guardar(guardada.asignadaA(otro.id())).block();

        assertThat(entregas.findById(entrega.id()).block().originArrivedAt()).isNull();
    }

    @Test
    void conPosicionesLaEntregaSaleSoloDespuesDePasarPorElOrigen() {
        ciclo.alLlegarPosicion(posicion(1, 4.80)).block();
        assertThat(entregas.findById(entrega.id()).block().status())
                .isEqualTo(DeliveryStatus.PENDING);

        ciclo.alLlegarPosicion(posicion(2, 4.75)).block();
        ciclo.alLlegarPosicion(posicion(3, 4.80)).block();

        Delivery guardada = entregas.findById(entrega.id()).block();
        assertThat(guardada.status()).isEqualTo(DeliveryStatus.IN_TRANSIT);
        assertThat(guardada.originArrivedAt().toInstant())
                .isEqualTo(ahora.plusMinutes(2).toInstant());
        assertThat(guardada.actualDepartureAt().toInstant())
                .isEqualTo(ahora.plusMinutes(3).toInstant());
    }

    private PosicionDeVehiculo posicion(int minuto, double lat) {
        return new PosicionDeVehiculo(vehiculoId, ahora.plusMinutes(minuto), lat, -74.05);
    }

    @Test
    void dosConfirmacionesSimultaneasSoloUnaGana() {
        Delivery enCurso = entregas.save(entrega.enTransito(ahora.plusMinutes(5))).block();
        Delivery entregada = enCurso.entregada(ahora.plusHours(1));

        List<Boolean> resultados =
                Flux.merge(
                                store.transicionar(entregada, EN_CURSO),
                                store.transicionar(entregada, EN_CURSO))
                        .collectList()
                        .block();

        assertThat(resultados).containsExactlyInAnyOrder(true, false);
        assertThat(entregas.findById(entrega.id()).block().status())
                .isEqualTo(DeliveryStatus.DELIVERED);
    }
}
