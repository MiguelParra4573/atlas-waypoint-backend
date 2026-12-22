package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRow;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import com.promethea.atlas.waypoint.telemetry.domain.Position;
import com.promethea.atlas.waypoint.telemetry.domain.RangoDeRecorrido;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** El recorrido contra Postgres real, con su plan de consulta. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class ConsultaDePosicionesAdapterTests {

    private static final OffsetDateTime BASE = OffsetDateTime.parse("2026-12-15T10:00:00Z");

    @Autowired ConsultaDePosicionesAdapter adaptador;
    @Autowired PositionRepository posiciones;
    @Autowired VehicleRepository vehiculos;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;

    VehicleRow vehiculo;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        vehiculo = vehiculos.save(VehicleRows.nueva("CON001", "VAN", 1000)).block();
    }

    private void guardar(int minuto) {
        posiciones
                .save(
                        Position.deTelemetria(
                                vehiculo.id(),
                                BASE.plusMinutes(minuto),
                                new BigDecimal("4.710000"),
                                new BigDecimal("-74.070000"),
                                new BigDecimal("30.0"),
                                (short) 90))
                .block();
    }

    @Test
    void laUltimaEsLaDeTsMasReciente() {
        for (int minuto : new int[] {5, 1, 9}) {
            guardar(minuto);
        }

        StepVerifier.create(adaptador.ultima(vehiculo.id()))
                .assertNext(
                        p ->
                                assertThat(p.ts().toInstant())
                                        .isEqualTo(BASE.plusMinutes(9).toInstant()))
                .verifyComplete();
        StepVerifier.create(adaptador.ultima(java.util.UUID.randomUUID())).verifyComplete();
    }

    @Test
    void elRecorridoRespetaElRangoYElLimite() {
        for (int minuto : new int[] {0, 10, 5, 20, 30}) {
            guardar(minuto);
        }
        RangoDeRecorrido rango = new RangoDeRecorrido(BASE.plusMinutes(1), BASE.plusMinutes(25));

        List<Position> todas = adaptador.recorrido(vehiculo.id(), rango, 100).collectList().block();
        List<Position> dos = adaptador.recorrido(vehiculo.id(), rango, 2).collectList().block();

        assertThat(todas)
                .extracting(p -> p.ts().toInstant())
                .containsExactly(
                        BASE.plusMinutes(5).toInstant(),
                        BASE.plusMinutes(10).toInstant(),
                        BASE.plusMinutes(20).toInstant());
        assertThat(dos)
                .extracting(p -> p.ts().toInstant())
                .containsExactly(BASE.plusMinutes(5).toInstant(), BASE.plusMinutes(10).toInstant());
    }

    @Test
    void elRecorridoUsaElIndice() {
        guardar(0);
        // Con la tabla casi vacía Postgres prefiere leerla entera: se apaga en la misma conexión.
        String sql =
                "EXPLAIN SELECT * FROM position WHERE vehicle_id = '"
                        + vehiculo.id()
                        + "' AND ts >= now() - interval '2 hours' AND ts < now()"
                        + " ORDER BY ts LIMIT 2400";
        String plan =
                db.inConnection(
                                conexion ->
                                        Flux.from(
                                                        conexion.createStatement(
                                                                        "SET enable_seqscan = off")
                                                                .execute())
                                                .flatMap(r -> Mono.from(r.getRowsUpdated()))
                                                .thenMany(
                                                        Flux.from(
                                                                conexion.createStatement(sql)
                                                                        .execute()))
                                                .flatMap(
                                                        r ->
                                                                Flux.from(
                                                                        r.map(
                                                                                (fila, meta) ->
                                                                                        String
                                                                                                .valueOf(
                                                                                                        fila
                                                                                                                .get(
                                                                                                                        0)))))
                                                .collectList()
                                                .map(filas -> String.join("\n", filas)))
                        .block();

        assertThat(plan).contains("uk_position_vehicle_ts").doesNotContain("Seq Scan on position");
    }
}
