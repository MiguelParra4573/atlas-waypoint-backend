package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRow;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import com.promethea.atlas.waypoint.telemetry.application.UltimaPosicion;
import com.promethea.atlas.waypoint.telemetry.domain.Position;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** La reconstrucción de Redis lee de Postgres la posición más nueva de cada vehículo. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class UltimasDelHistorialAdapterTests {

    private static final OffsetDateTime BASE = OffsetDateTime.parse("2026-12-15T10:00:00Z");

    @Autowired DatabaseCleaner limpiador;
    @Autowired PositionRepository posiciones;
    @Autowired VehicleRepository vehiculos;
    @Autowired UltimasDelHistorialAdapter adaptador;

    private void guardar(VehicleRow v, int minuto) {
        posiciones
                .save(
                        Position.deTelemetria(
                                v.id(),
                                BASE.plusMinutes(minuto),
                                new BigDecimal("4.710000"),
                                new BigDecimal("-74.070000"),
                                new BigDecimal("30.0"),
                                (short) 90))
                .block();
    }

    @Test
    void unaPorVehiculoLaMasReciente() {
        limpiador.limpiar();
        VehicleRow uno = vehiculos.save(VehicleRows.nueva("ULT001", "VAN", 1000)).block();
        VehicleRow dos = vehiculos.save(VehicleRows.nueva("ULT002", "VAN", 1000)).block();
        vehiculos.save(VehicleRows.nueva("ULT003", "VAN", 1000)).block();
        for (int minuto : new int[] {1, 5, 3}) {
            guardar(uno, minuto);
            guardar(dos, minuto + 10);
        }

        List<UltimaPosicion> ultimas = adaptador.ultimaPorVehiculo().collectList().block();

        Map<UUID, Instant> porVehiculo =
                ultimas.stream()
                        .collect(
                                Collectors.toMap(
                                        UltimaPosicion::vehicleId, p -> p.ts().toInstant()));
        assertThat(porVehiculo)
                .containsOnly(
                        Map.entry(uno.id(), BASE.plusMinutes(5).toInstant()),
                        Map.entry(dos.id(), BASE.plusMinutes(15).toInstant()));
    }
}
