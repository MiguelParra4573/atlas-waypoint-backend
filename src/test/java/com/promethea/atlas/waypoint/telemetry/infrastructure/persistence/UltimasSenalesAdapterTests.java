package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.alert.application.UltimasSenales.UltimaSenal;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;

/** El adaptador del barrido de NO_SIGNAL contra Postgres real. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class UltimasSenalesAdapterTests {

    private static final OffsetDateTime T0 = OffsetDateTime.parse("2026-12-15T10:00:00Z");

    @Autowired UltimasSenalesAdapter senales;

    @Autowired VehicleRepository vehiculos;

    @Autowired DatabaseClient db;

    @Autowired DatabaseCleaner limpiador;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
    }

    private UUID vehiculo(String placa, VehicleStatus estado) {
        var fila =
                Objects.requireNonNull(
                        vehiculos.save(VehicleRows.nueva(placa, "TRUCK", 5000)).block());
        return Objects.requireNonNull(
                vehiculos.save(VehicleRows.conEstado(fila, estado)).block().id());
    }

    private void posicion(UUID vehicleId, OffsetDateTime ts) {
        db.sql(
                        "INSERT INTO position (vehicle_id, ts, lat, lon, speed_kmh)"
                                + " VALUES (:v, :ts, -12.05, -77.04, 40)")
                .bind("v", vehicleId)
                .bind("ts", ts)
                .then()
                .block();
    }

    private List<UltimaSenal> leer() {
        return senales.deVehiculosOperativos().collectList().block();
    }

    @Test
    void devuelveLaUltimaPosicionDeCadaVehiculoActivo() {
        UUID activo = vehiculo("SEN001", VehicleStatus.ACTIVE);
        posicion(activo, T0);
        posicion(activo, T0.plusMinutes(7));
        posicion(activo, T0.plusMinutes(3));

        assertThat(leer())
                .singleElement()
                .satisfies(
                        senal -> {
                            assertThat(senal.vehicleId()).isEqualTo(activo);
                            assertThat(senal.lat()).isEqualTo(-12.05);
                            assertThat(senal.lon()).isEqualTo(-77.04);
                            assertThat(senal.ts().toInstant())
                                    .isEqualTo(T0.plusMinutes(7).toInstant());
                        });
    }

    @Test
    void ignoraVehiculosNoActivosYSinPosiciones() {
        UUID enMantenimiento = vehiculo("SEN002", VehicleStatus.MAINTENANCE);
        posicion(enMantenimiento, T0);
        vehiculo("SEN003", VehicleStatus.ACTIVE);

        assertThat(leer()).isEmpty();
    }
}
