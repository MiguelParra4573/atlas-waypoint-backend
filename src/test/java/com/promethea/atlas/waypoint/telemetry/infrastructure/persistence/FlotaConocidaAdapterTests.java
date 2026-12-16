package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRow;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import reactor.test.StepVerifier;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class FlotaConocidaAdapterTests {

    @Autowired FlotaConocidaAdapter flota;

    @Autowired VehicleRepository vehiculos;

    @Autowired DatabaseCleaner limpiador;

    VehicleRow vehiculo;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        vehiculo = vehiculos.save(VehicleRows.nueva("TEL001", "TRUCK", 5000)).block();
    }

    @Test
    void elVehiculoGuardadoExiste() {
        StepVerifier.create(flota.existe(Objects.requireNonNull(vehiculo.id())))
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    void unIdInventadoNoExiste() {
        StepVerifier.create(flota.existe(UUID.randomUUID())).expectNext(false).verifyComplete();
    }
}
