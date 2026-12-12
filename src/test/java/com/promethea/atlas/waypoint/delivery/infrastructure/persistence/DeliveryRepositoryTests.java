package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRow;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.test.StepVerifier;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class DeliveryRepositoryTests {

    @Autowired DatabaseCleaner limpiador;

    @Autowired DeliveryRepository entregas;

    @Autowired LocationRepository ubicaciones;

    @Autowired VehicleRepository vehiculos;

    @Autowired DatabaseClient client;

    VehicleRow vehiculo;
    Location origen;
    Location destino;
    OffsetDateTime ahora;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        vehiculo = vehiculos.save(VehicleRows.nueva("ENT001", "TRUCK", 5000)).block();
        origen =
                ubicaciones
                        .save(
                                Location.nueva(
                                        "Bodega norte",
                                        new BigDecimal("4.750000"),
                                        new BigDecimal("-74.050000"),
                                        150))
                        .block();
        destino =
                ubicaciones
                        .save(
                                Location.nueva(
                                        "Cliente sur",
                                        new BigDecimal("4.580000"),
                                        new BigDecimal("-74.120000"),
                                        80))
                        .block();
        ahora = OffsetDateTime.now(ZoneOffset.UTC);
    }

    private Delivery nueva(OffsetDateTime inicio, OffsetDateTime fin) {
        return Delivery.nueva(origen.id(), destino.id(), inicio, fin);
    }

    @Test
    void seCreaSinVehiculoYSeAsignaDespues() {
        Delivery sinAsignar = entregas.save(nueva(ahora, ahora.plusHours(2))).block();

        assertThat(sinAsignar.vehicleId()).isNull();
        assertThat(sinAsignar.status()).isEqualTo(DeliveryStatus.PENDING);

        Delivery asignada = entregas.save(sinAsignar.asignadaA(vehiculo.id())).block();
        assertThat(asignada.vehicleId()).isEqualTo(vehiculo.id());

        StepVerifier.create(entregas.findSinAsignar(10, 0)).verifyComplete();
    }

    @Test
    void rechazaLaVentanaInvertida() {
        Delivery entrega = entregas.save(nueva(ahora, ahora.plusHours(2))).block();

        // Por SQL directo: el dominio no deja construir una ventana invertida.
        verificaRechazo(
                client.sql("UPDATE delivery SET planned_end = :fin WHERE id = :id")
                        .bind("fin", ahora.minusHours(1))
                        .bind("id", entrega.id()),
                "ck_delivery_window");
    }

    @Test
    void recorreElCicloDeVidaCompleto() {
        Delivery entrega = entregas.save(nueva(ahora, ahora.plusHours(2))).block();
        entrega = entregas.save(entrega.asignadaA(vehiculo.id())).block();
        entrega = entregas.save(entrega.enTransito(ahora.plusMinutes(5))).block();
        assertThat(entrega.status()).isEqualTo(DeliveryStatus.IN_TRANSIT);

        entrega = entregas.save(entrega.retrasada()).block();
        assertThat(entrega.status()).isEqualTo(DeliveryStatus.DELAYED);
        assertThat(entrega.status().terminal()).isFalse();

        entrega = entregas.save(entrega.entregada(ahora.plusHours(1))).block();
        assertThat(entrega.status()).isEqualTo(DeliveryStatus.DELIVERED);
        assertThat(entrega.aTiempo()).isTrue();
        assertThat(entrega.actualDepartureAt()).isNotNull();
    }

    @Test
    void encuentraLaEntregaActivaDelVehiculoYLasVencidas() {
        Delivery posterior = entregas.save(nueva(ahora, ahora.plusHours(2))).block();
        entregas.save(posterior.asignadaA(vehiculo.id())).block();
        Delivery activa = entregas.save(nueva(ahora.minusHours(3), ahora.minusHours(1))).block();
        activa = entregas.save(activa.asignadaA(vehiculo.id())).block();
        Delivery cerrada = entregas.save(nueva(ahora.minusHours(5), ahora.minusHours(4))).block();
        cerrada = entregas.save(cerrada.asignadaA(vehiculo.id())).block();
        entregas.save(cerrada.entregada(ahora.minusHours(4))).block();

        Delivery esperada = activa;
        StepVerifier.create(entregas.findActivasPorVehiculo(vehiculo.id()))
                .assertNext(d -> assertThat(d.id()).isEqualTo(esperada.id()))
                .assertNext(d -> assertThat(d.id()).isEqualTo(posterior.id()))
                .verifyComplete();

        StepVerifier.create(entregas.findVencidasSinEntregar(ahora))
                .assertNext(d -> assertThat(d.id()).isEqualTo(esperada.id()))
                .verifyComplete();
    }

    @Test
    void calculaElCumplimientoDeEntregas() {
        Delivery aTiempo = entregas.save(nueva(ahora.minusHours(3), ahora.minusHours(1))).block();
        entregas.save(aTiempo.entregada(ahora.minusHours(2))).block();
        Delivery tarde = entregas.save(nueva(ahora.minusHours(3), ahora.minusHours(2))).block();
        entregas.save(tarde.entregada(ahora.minusMinutes(30))).block();

        StepVerifier.create(entregas.calcularCumplimiento(ahora.minusHours(6)))
                .assertNext(
                        c -> {
                            assertThat(c.cerradas()).isEqualTo(2);
                            assertThat(c.aTiempo()).isEqualTo(1);
                            assertThat(c.porcentaje()).isEqualTo(50d);
                        })
                .verifyComplete();
    }

    @Test
    void rechazaLaCargaCero() {
        Delivery entrega = entregas.save(nueva(ahora, ahora.plusHours(2))).block();

        // Por SQL directo: el dominio no deja construir una carga de cero.
        verificaRechazo(
                client.sql("UPDATE delivery SET cargo_kg = 0 WHERE id = :id")
                        .bind("id", entrega.id()),
                "ck_delivery_cargo");
    }

    private static void verificaRechazo(
            DatabaseClient.GenericExecuteSpec sentencia, String restriccion) {
        StepVerifier.create(sentencia.fetch().rowsUpdated())
                .expectErrorSatisfies(
                        error ->
                                assertThat(error)
                                        .isInstanceOf(DataIntegrityViolationException.class)
                                        .hasMessageContaining(restriccion))
                .verify();
    }
}
