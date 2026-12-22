package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.test.StepVerifier;

/** Lo que garantiza el esquema de 014 y 015, sin pasar por los servicios. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class TiposYDispositivosRepositoryTests {

    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired VehicleRepository vehiculos;

    @BeforeEach
    void limpiar() {
        limpiador.limpiar();
    }

    private void ejecutar(String sql) {
        db.sql(sql).fetch().rowsUpdated().block();
    }

    @Test
    void vehicleTypeRechazaUnTipoFueraDelCatalogo() {
        StepVerifier.create(vehiculos.save(VehicleRows.nueva("ABC123", "NO_EXISTE", null)))
                .expectError(DataIntegrityViolationException.class)
                .verify();
    }

    @Test
    void elCatalogoRechazaCodigosConFormatoLibre() {
        StepVerifier.create(
                        db.sql("INSERT INTO vehicle_type (code, name) VALUES ('mal codigo', 'X')")
                                .fetch()
                                .rowsUpdated())
                .expectError(DataIntegrityViolationException.class)
                .verify();
    }

    @Test
    void elCatalogoViveSembradoConLosCuatroTiposBase() {
        StepVerifier.create(
                        db.sql(
                                        "SELECT count(*) AS n FROM vehicle_type WHERE code IN"
                                                + " ('VAN','TRUCK','MOTORCYCLE','CAR')")
                                .map(f -> f.get("n", Long.class))
                                .one())
                .expectNext(4L)
                .verifyComplete();
    }

    @Test
    void elImeiDebeTenerQuinceDigitos() {
        StepVerifier.create(
                        db.sql("INSERT INTO gps_device (imei, model) VALUES ('123', 'GT06')")
                                .fetch()
                                .rowsUpdated())
                .expectError(DataIntegrityViolationException.class)
                .verify();
    }

    @Test
    void elIndiceParcialSoloRestringeLosActivos() {
        UUID v = vehiculos.save(VehicleRows.nueva("ABC123", "VAN", null)).block().id();
        ejecutar(
                "INSERT INTO gps_device (imei, model, vehicle_id) VALUES ('490154203237518', 'A',"
                        + " '"
                        + v
                        + "')");
        // un dispositivo de baja con el mismo vehiculo no choca
        ejecutar(
                "INSERT INTO gps_device (imei, model, vehicle_id, active) VALUES"
                        + " ('356938035643809', 'B', '"
                        + v
                        + "', false)");

        StepVerifier.create(
                        db.sql(
                                        "INSERT INTO gps_device (imei, model, vehicle_id) VALUES"
                                                + " ('353879234252633', 'C', '"
                                                + v
                                                + "')")
                                .fetch()
                                .rowsUpdated())
                .expectError(DataIntegrityViolationException.class)
                .verify();
    }
}
