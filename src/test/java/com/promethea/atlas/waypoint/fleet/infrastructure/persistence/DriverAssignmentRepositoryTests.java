package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.fleet.domain.Driver;
import com.promethea.atlas.waypoint.fleet.domain.DriverAssignment;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import reactor.test.StepVerifier;

/**
 * El invariante "una sola asignación vigente" lo imponen dos índices únicos parciales del esquema.
 * Estas pruebas verifican que la base los aplica de verdad, no que la aplicación los recuerde.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class DriverAssignmentRepositoryTests {

    @Autowired DatabaseCleaner limpiador;

    @Autowired DriverAssignmentRepository asignaciones;

    @Autowired DriverRepository conductores;

    @Autowired VehicleRepository vehiculos;

    /**
     * Instante fijo. El dominio exige el inicio como parámetro —no hay sobrecarga que lea el reloj
     * del sistema— y eso es justo lo que vuelve repetible esta prueba.
     */
    static final OffsetDateTime INICIO = OffsetDateTime.of(2026, 10, 1, 8, 0, 0, 0, ZoneOffset.UTC);

    Driver conductor;
    Driver otroConductor;
    VehicleRow vehiculo;
    VehicleRow otroVehiculo;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        conductor = conductores.save(Driver.nuevo("Ana Pérez", "CC-1")).block();
        otroConductor = conductores.save(Driver.nuevo("Luis Gómez", "CC-2")).block();
        vehiculo = vehiculos.save(VehicleRows.nueva("ASG001", "VAN", 1000)).block();
        otroVehiculo = vehiculos.save(VehicleRows.nueva("ASG002", "VAN", 1000)).block();
    }

    @Test
    void unVehiculoNoAdmiteDosConductoresVigentes() {
        asignaciones.save(DriverAssignment.nueva(conductor.id(), vehiculo.id(), INICIO)).block();

        StepVerifier.create(
                        asignaciones.save(
                                DriverAssignment.nueva(otroConductor.id(), vehiculo.id(), INICIO)))
                .expectError(DataIntegrityViolationException.class)
                .verify();
    }

    @Test
    void unConductorNoAdmiteDosVehiculosVigentes() {
        asignaciones.save(DriverAssignment.nueva(conductor.id(), vehiculo.id(), INICIO)).block();

        StepVerifier.create(
                        asignaciones.save(
                                DriverAssignment.nueva(conductor.id(), otroVehiculo.id(), INICIO)))
                .expectError(DataIntegrityViolationException.class)
                .verify();
    }

    @Test
    void alCerrarLaAsignacionElVehiculoQuedaLibre() {
        DriverAssignment vigente =
                asignaciones
                        .save(DriverAssignment.nueva(conductor.id(), vehiculo.id(), INICIO))
                        .block();
        asignaciones.save(vigente.cerrada(OffsetDateTime.now(ZoneOffset.UTC))).block();

        DriverAssignment nueva =
                asignaciones
                        .save(DriverAssignment.nueva(otroConductor.id(), vehiculo.id(), INICIO))
                        .block();

        assertThat(nueva.vigente()).isTrue();
        StepVerifier.create(asignaciones.findByVehicleIdAndEndedAtIsNull(vehiculo.id()))
                .assertNext(a -> assertThat(a.driverId()).isEqualTo(otroConductor.id()))
                .verifyComplete();
    }

    @Test
    void sabeQuienConduciaEnUnMomentoPasado() {
        OffsetDateTime ahora = OffsetDateTime.now(ZoneOffset.UTC);
        DriverAssignment primera =
                asignaciones
                        .save(
                                DriverAssignment.nueva(
                                        conductor.id(), vehiculo.id(), ahora.minusHours(2)))
                        .block();
        asignaciones.save(primera.cerrada(ahora.minusHours(1))).block();
        asignaciones
                .save(
                        DriverAssignment.nueva(
                                otroConductor.id(), vehiculo.id(), ahora.minusHours(1)))
                .block();
        OffsetDateTime durantePrimera = ahora.minusMinutes(90);

        StepVerifier.create(asignaciones.findVigenteEn(vehiculo.id(), durantePrimera))
                .assertNext(a -> assertThat(a.driverId()).isEqualTo(conductor.id()))
                .verifyComplete();
    }

    /**
     * El dominio ya no deja construir este periodo con {@code cerrada}; por eso la fila se arma con
     * el constructor canónico, para probar que ck_driver_assignment_period también lo rechaza.
     */
    @Test
    void rechazaElPeriodoInvertido() {
        DriverAssignment invertida =
                new DriverAssignment(
                        null, conductor.id(), vehiculo.id(), INICIO, INICIO.minusHours(1));

        StepVerifier.create(asignaciones.save(invertida))
                .expectErrorSatisfies(
                        e ->
                                assertThat(e)
                                        .isInstanceOf(DataIntegrityViolationException.class)
                                        .hasMessageContaining("ck_driver_assignment_period"))
                .verify();
    }
}
