package com.promethea.atlas.waypoint.delivery.infrastructure.telemetry;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRow;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.test.StepVerifier;

/** Lectura de la última posición contra Postgres real. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class UltimaPosicionAdapterTests {

    private static final OffsetDateTime BASE = OffsetDateTime.parse("2026-12-15T10:00:00Z");

    @Autowired UltimaPosicionAdapter adaptador;
    @Autowired DatabaseClient db;
    @Autowired VehicleRepository vehiculos;
    @Autowired DatabaseCleaner limpiador;

    private UUID vehiculo;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        vehiculo = guardarVehiculo("POS001");
    }

    @Test
    void devuelveLaMasReciente() {
        insertar(vehiculo, BASE.plusMinutes(10), 4.70, -74.00);
        insertar(vehiculo, BASE.plusMinutes(30), 4.80, -74.10);
        insertar(vehiculo, BASE.plusMinutes(20), 4.75, -74.05);

        StepVerifier.create(adaptador.de(vehiculo))
                .assertNext(
                        p -> {
                            assertThat(p.vehicleId()).isEqualTo(vehiculo);
                            assertThat(p.ts().toInstant())
                                    .isEqualTo(BASE.plusMinutes(30).toInstant());
                            assertThat(p.lat()).isEqualTo(4.80);
                            assertThat(p.lon()).isEqualTo(-74.10);
                        })
                .verifyComplete();
    }

    @Test
    void sinPosicionesDevuelveVacio() {
        UUID otro = guardarVehiculo("POS002");
        insertar(vehiculo, BASE, 4.75, -74.05);

        StepVerifier.create(adaptador.de(otro)).verifyComplete();
    }

    private void insertar(UUID vehicleId, OffsetDateTime ts, double lat, double lon) {
        db.sql(
                        """
                        INSERT INTO position (vehicle_id, ts, ingested_at, lat, lon)
                        VALUES (:v, :ts, :ts, :lat, :lon)
                        """)
                .bind("v", vehicleId)
                .bind("ts", ts)
                .bind("lat", lat)
                .bind("lon", lon)
                .fetch()
                .rowsUpdated()
                .block();
    }

    private UUID guardarVehiculo(String placa) {
        VehicleRow fila =
                VehicleRows.conEstado(VehicleRows.nueva(placa, "VAN", 1000), VehicleStatus.IDLE);
        return Objects.requireNonNull(vehiculos.save(fila).block().id());
    }
}
