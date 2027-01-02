package com.promethea.atlas.waypoint.delivery;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.PaquetesDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.delivery.application.CambiosDeEntrega;
import com.promethea.atlas.waypoint.delivery.application.CicloDeEntregaService;
import com.promethea.atlas.waypoint.delivery.application.DeliveryService;
import com.promethea.atlas.waypoint.delivery.application.FiltroDeEntregas;
import com.promethea.atlas.waypoint.delivery.application.LocationService;
import com.promethea.atlas.waypoint.delivery.application.PosicionDeVehiculo;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import com.promethea.atlas.waypoint.delivery.domain.FailureReason;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.domain.LocationInUseException;
import com.promethea.atlas.waypoint.delivery.domain.PackageManagedByWorkdayException;
import com.promethea.atlas.waypoint.delivery.infrastructure.persistence.DeliveryRepository;
import com.promethea.atlas.waypoint.delivery.infrastructure.persistence.LocationRepository;
import com.promethea.atlas.waypoint.fleet.application.VehicleService;
import com.promethea.atlas.waypoint.fleet.domain.VehicleInUseException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * Un paquete solo lo mueve su jornada: nada de lo que maneja entregas sueltas lo ve ni lo cambia.
 * Las entregas vigiladas, la ficha del vehículo y los indicadores lo prueban en sus módulos.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class AislamientoDePaquetesTests {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 15);
    private static final OffsetDateTime AHORA = OffsetDateTime.parse("2026-12-15T15:00:00Z");

    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired DeliveryRepository entregas;
    @Autowired LocationRepository puntos;
    @Autowired VehicleRepository vehiculos;
    @Autowired CicloDeEntregaService ciclo;
    @Autowired CambiosDeEntrega cambios;
    @Autowired DeliveryService servicio;
    @Autowired LocationService ubicaciones;
    @Autowired VehicleService flota;

    private UUID vehiculo;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        vehiculo = vehiculos.save(VehicleRows.nueva("AIS001", "TRUCK", 5000)).block().id();
    }

    private UUID paquete(LocalDate fecha, String jornada, String estado) {
        return PaquetesDePrueba.guardar(db, vehiculo, fecha, jornada, estado, fecha + "T23:00:00Z");
    }

    private Delivery suelta() {
        Location origen =
                puntos.save(
                                Location.nueva(
                                        "Bodega",
                                        new BigDecimal("-0.100000"),
                                        new BigDecimal("-78.500000"),
                                        100))
                        .block();
        Location destino =
                puntos.save(
                                Location.nueva(
                                        "Tienda",
                                        new BigDecimal("-0.300000"),
                                        new BigDecimal("-78.500000"),
                                        100))
                        .block();
        return Delivery.nueva(origen.id(), destino.id(), AHORA.minusHours(1), AHORA.plusHours(1));
    }

    private Delivery leer(UUID id) {
        return entregas.findById(id).block();
    }

    @Test
    void elPaqueteDeMananaNoSaleHoy() {
        UUID deHoy = paquete(HOY, "CONFIRMED", "PENDING");
        UUID deManana = paquete(HOY.plusDays(1), "CONFIRMED", "PENDING");
        UUID suelta = entregas.save(suelta().asignadaA(vehiculo)).block().id();

        ciclo.alLlegarPosicion(new PosicionDeVehiculo(vehiculo, AHORA, -0.1, -78.5)).block();
        ciclo.alLlegarPosicion(new PosicionDeVehiculo(vehiculo, AHORA.plusMinutes(5), -0.15, -78.5))
                .block();

        for (UUID id : new UUID[] {deHoy, deManana}) {
            assertThat(leer(id).status()).isEqualTo(DeliveryStatus.PENDING);
            assertThat(leer(id).originArrivedAt()).isNull();
        }
        assertThat(leer(suelta).status()).isEqualTo(DeliveryStatus.IN_TRANSIT);
    }

    @Test
    void unPaqueteVencidoNoPasaARetrasadoNiAbreAlerta() {
        UUID vencido = paquete(HOY, "IN_PROGRESS", "IN_TRANSIT");

        StepVerifier.create(ciclo.marcarVencidas()).verifyComplete();

        assertThat(leer(vencido).status()).isEqualTo(DeliveryStatus.IN_TRANSIT);
        assertThat(db.sql("SELECT count(*) FROM alert").mapValue(Long.class).one().block())
                .isZero();
    }

    @Test
    void elPaqueteDeUnBorradorNoEstaEnLaBandeja() {
        UUID borrador = paquete(HOY, "DRAFT", "PENDING");
        db.sql("UPDATE delivery SET vehicle_id = NULL").then().block();
        UUID suelta = entregas.save(suelta()).block().id();

        var bandeja = servicio.pendientes(new PageParams(0, 50)).block();

        assertThat(bandeja.items()).extracting(Delivery::id).containsExactly(suelta);
        assertThat(bandeja.total()).isEqualTo(1);
        rechaza(servicio.asignar(borrador, vehiculo));
        assertThat(leer(borrador).vehicleId()).isNull();
    }

    @Test
    void elListadoYLaTarjetaDelVehiculoTraenSoloLasSueltas() {
        paquete(HOY, "IN_PROGRESS", "IN_TRANSIT");
        UUID suelta = entregas.save(suelta().asignadaA(vehiculo)).block().id();

        var listado = servicio.listar(FiltroDeEntregas.ninguno(), new PageParams(0, 50)).block();
        var tarjeta = servicio.delVehiculo(vehiculo).block();

        assertThat(listado.items()).extracting(Delivery::id).containsExactly(suelta);
        assertThat(listado.total()).isEqualTo(1);
        assertThat(tarjeta.todas()).extracting(Delivery::id).containsExactly(suelta);
        assertThat(tarjeta.activas()).extracting(Delivery::id).containsExactly(suelta);
    }

    @Test
    void noSeConfirmaNiSeCierraComoEntregaSuelta() {
        UUID enCurso = paquete(HOY, "IN_PROGRESS", "IN_TRANSIT");

        rechaza(ciclo.confirmar(enCurso));
        rechaza(ciclo.noEntregar(enCurso, FailureReason.REJECTED));

        assertThat(leer(enCurso).status()).isEqualTo(DeliveryStatus.IN_TRANSIT);
    }

    /** Aquí los paquetes sí cuentan: el vehículo sigue en la calle. */
    @Test
    void cerrarUnaSueltaNoLiberaElVehiculoEnPlenaJornada() {
        UUID enCurso = paquete(HOY, "IN_PROGRESS", "IN_TRANSIT");
        db.sql("UPDATE vehicle SET status = 'ACTIVE'").then().block();
        Delivery suelta = entregas.save(suelta().asignadaA(vehiculo).enTransito(AHORA)).block();

        cerrar(suelta);
        assertThat(vehiculos.findById(vehiculo).block().status()).isEqualTo(VehicleStatus.ACTIVE);

        cerrar(leer(enCurso));
        assertThat(vehiculos.findById(vehiculo).block().status()).isEqualTo(VehicleStatus.IDLE);
    }

    private void cerrar(Delivery entrega) {
        cambios.transicionar(entrega.entregada(AHORA), Set.of(DeliveryStatus.IN_TRANSIT)).block();
    }

    @Test
    void unVehiculoConPaquetesEnCursoNoSeRetira() {
        paquete(HOY, "IN_PROGRESS", "IN_TRANSIT");

        StepVerifier.create(flota.retirar(vehiculo))
                .expectError(VehicleInUseException.class)
                .verify();
    }

    @Test
    void laUbicacionDeUnPaqueteNoSeListaNiSeBorra() {
        UUID id = paquete(HOY, "DRAFT", "PENDING");
        UUID destino = leer(id).destinationLocationId();

        var lista = ubicaciones.listar(null, new PageParams(0, 50)).block();

        assertThat(lista.items()).extracting(Location::name).containsExactly("Centro");
        assertThat(lista.total()).isEqualTo(1);
        // Ni aunque sus paquetes ya no apunten a ella: todavía es una parada de la jornada.
        db.sql("DELETE FROM delivery").then().block();
        StepVerifier.create(ubicaciones.borrar(destino))
                .expectError(LocationInUseException.class)
                .verify();
    }

    private static void rechaza(Mono<Delivery> cambio) {
        StepVerifier.create(cambio).expectError(PackageManagedByWorkdayException.class).verify();
    }
}
