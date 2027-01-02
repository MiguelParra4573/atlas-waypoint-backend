package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.PaquetesDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.telemetry.application.ExencionDeFicha;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.test.StepVerifier;

/**
 * La consulta del panel contra Postgres real; los datos se insertan con SQL, sin importar fleet.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class FichasDeVehiculosAdapterTests {

    @Autowired FichasDeVehiculosAdapter adaptador;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;

    UUID vehiculo;

    private UUID insertar(String sql) {
        return db.sql(sql + " RETURNING id").map(f -> f.get(0, UUID.class)).one().block();
    }

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        vehiculo =
                insertar(
                        "INSERT INTO vehicle (plate, type, capacity_kg) VALUES"
                                + " ('FIC001','VAN',800)");
    }

    @Test
    void traeLaEntregaActivaYElConductor() {
        UUID origen = insertar("INSERT INTO location (name, lat, lon) VALUES ('A', 4.7, -74.0)");
        UUID destino = insertar("INSERT INTO location (name, lat, lon) VALUES ('B', 4.8, -74.1)");
        UUID activa =
                insertar(
                        "INSERT INTO delivery (vehicle_id, origin_location_id,"
                            + " destination_location_id, planned_start, planned_end, status) VALUES"
                            + " ('"
                                + vehiculo
                                + "','"
                                + origen
                                + "','"
                                + destino
                                + "', now(), now() + interval '2 hours', 'IN_TRANSIT')");
        db.sql(
                        "INSERT INTO delivery (vehicle_id, origin_location_id,"
                            + " destination_location_id, planned_start, planned_end, status) VALUES"
                            + " ('"
                                + vehiculo
                                + "','"
                                + origen
                                + "','"
                                + destino
                                + "', now() - interval '1 day', now() - interval '20 hours',"
                                + " 'DELIVERED')")
                .fetch()
                .rowsUpdated()
                .block();
        UUID conductor = insertar("INSERT INTO driver (full_name) VALUES ('Ana Pérez')");
        db.sql(
                        "INSERT INTO driver_assignment (driver_id, vehicle_id) VALUES ('"
                                + conductor
                                + "','"
                                + vehiculo
                                + "')")
                .fetch()
                .rowsUpdated()
                .block();

        StepVerifier.create(adaptador.buscar(vehiculo))
                .assertNext(
                        f -> {
                            assertThat(f.plate()).isEqualTo("FIC001");
                            assertThat(f.entrega()).isNotNull();
                            assertThat(f.entrega().id()).isEqualTo(activa);
                            assertThat(f.entrega().status()).isEqualTo("IN_TRANSIT");
                            assertThat(f.conductor()).isNotNull();
                            assertThat(f.conductor().driverId()).isEqualTo(conductor);
                            assertThat(f.conductor().fullName()).isEqualTo("Ana Pérez");
                        })
                .verifyComplete();
    }

    @Test
    void unPaqueteDeSuJornadaNoEsLaEntregaActiva() {
        PaquetesDePrueba.guardar(
                db,
                vehiculo,
                LocalDate.of(2026, 12, 15),
                "IN_PROGRESS",
                "IN_TRANSIT",
                "2026-12-15T23:00:00Z");

        StepVerifier.create(adaptador.buscar(vehiculo))
                .assertNext(f -> assertThat(f.entrega()).isNull())
                .verifyComplete();
    }

    @Test
    void sinEntregaNiConductorLosDejaNulos() {
        StepVerifier.create(adaptador.buscar(vehiculo))
                .assertNext(
                        f -> {
                            assertThat(f.vehicleId()).isEqualTo(vehiculo);
                            assertThat(f.type()).isEqualTo("VAN");
                            assertThat(f.typeName()).isEqualTo("Furgoneta");
                            assertThat(f.entrega()).isNull();
                            assertThat(f.conductor()).isNull();
                        })
                .verifyComplete();
    }

    @Test
    void traeLaExencionDePicoYPlaca() {
        db.sql(
                        "UPDATE vehicle SET pico_placa_exento = true, pico_placa_motivo ="
                                + " 'Salvoconducto', pico_placa_exento_hasta = '2027-06-30'")
                .fetch()
                .rowsUpdated()
                .block();

        StepVerifier.create(adaptador.buscar(vehiculo))
                .assertNext(
                        f ->
                                assertThat(f.exencion())
                                        .isEqualTo(
                                                new ExencionDeFicha(
                                                        "Salvoconducto",
                                                        LocalDate.of(2027, 6, 30))))
                .verifyComplete();
    }

    @Test
    void vehiculoInexistenteDaVacio() {
        StepVerifier.create(adaptador.buscar(UUID.randomUUID())).verifyComplete();
    }
}
