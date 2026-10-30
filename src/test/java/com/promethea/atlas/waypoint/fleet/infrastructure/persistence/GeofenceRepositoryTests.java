package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import reactor.test.StepVerifier;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class GeofenceRepositoryTests {

    private static final String POLIGONO =
            """
            [{"lat":4.70,"lon":-74.10},{"lat":4.80,"lon":-74.10},{"lat":4.80,"lon":-74.00},{"lat":4.70,"lon":-74.00}]
            """;

    @Autowired DatabaseCleaner limpiador;

    @Autowired GeofenceRepository geocercas;

    @Autowired VehicleGeofenceRepository asignaciones;

    @Autowired VehicleRepository vehiculos;

    Vehicle vehiculo;
    Geofence zona;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        vehiculo = vehiculos.save(Vehicle.nuevo("GEO001", "VAN", 1000)).block();
        zona = geocercas.save(Geofence.nueva("Centro", POLIGONO, 50)).block();
    }

    @Test
    void guardaElPoligonoYElLimiteDeLaZona() {
        StepVerifier.create(geocercas.findByName("Centro"))
                .assertNext(
                        g -> {
                            assertThat(g.polygon()).contains("\"lat\":4.70");
                            assertThat(g.speedLimitKmh()).isEqualTo(50);
                            assertThat(g.active()).isTrue();
                        })
                .verifyComplete();
    }

    @Test
    void soloLasActivasAlimentanElMotorDeReglas() {
        Geofence inactiva = geocercas.save(Geofence.nueva("Antigua", POLIGONO, null)).block();
        geocercas.save(inactiva.conActividad(false)).block();

        StepVerifier.create(geocercas.findByActiveTrue())
                .assertNext(g -> assertThat(g.name()).isEqualTo("Centro"))
                .verifyComplete();
    }

    @Test
    void asignarDosVecesLaMismaGeocercaNoDuplica() {
        assertThat(asignaciones.asignar(vehiculo.id(), zona.id()).block()).isEqualTo(1L);
        assertThat(asignaciones.asignar(vehiculo.id(), zona.id()).block()).isEqualTo(0L);

        StepVerifier.create(asignaciones.findGeofenceIdsByVehicleId(vehiculo.id()))
                .expectNext(zona.id())
                .verifyComplete();
        StepVerifier.create(asignaciones.findVehicleIdsByGeofenceId(zona.id()))
                .expectNext(vehiculo.id())
                .verifyComplete();
    }

    @Test
    void desasignarDejaAlVehiculoFueraDeLaEvaluacion() {
        asignaciones.asignar(vehiculo.id(), zona.id()).block();
        assertThat(asignaciones.desasignar(vehiculo.id(), zona.id()).block()).isEqualTo(1L);

        StepVerifier.create(asignaciones.findGeofenceIdsByVehicleId(vehiculo.id()))
                .verifyComplete();
    }
}
