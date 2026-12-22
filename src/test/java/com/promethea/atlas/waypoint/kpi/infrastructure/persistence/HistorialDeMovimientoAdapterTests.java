package com.promethea.atlas.waypoint.kpi.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.kpi.domain.MuestraDePosicion;
import com.promethea.atlas.waypoint.kpi.domain.RangoDeKpis;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;

/** La lectura de muestras de {@code position} contra un Postgres real. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class HistorialDeMovimientoAdapterTests {

    private static final OffsetDateTime BASE = OffsetDateTime.parse("2026-12-15T10:00:00Z");
    private static final RangoDeKpis RANGO =
            new RangoDeKpis(
                    OffsetDateTime.parse("2026-12-15T00:00:00Z"),
                    OffsetDateTime.parse("2026-12-16T00:00:00Z"));

    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired HistorialDeMovimientoAdapter adapter;

    @BeforeEach
    void limpiar() {
        limpiador.limpiar();
    }

    private UUID vehiculo(String placa) {
        return db.sql("INSERT INTO vehicle (plate, type) VALUES (:placa, 'VAN') RETURNING id")
                .bind("placa", placa)
                .map((fila, meta) -> fila.get("id", UUID.class))
                .one()
                .block();
    }

    private void posicion(UUID vehiculo, OffsetDateTime ts, @Nullable BigDecimal velocidad) {
        var spec =
                db.sql(
                                "INSERT INTO position (vehicle_id, ts, lat, lon, speed_kmh)"
                                        + " VALUES (:v, :ts, 4.7, -74.0, :vel)")
                        .bind("v", vehiculo)
                        .bind("ts", ts);
        spec =
                velocidad == null
                        ? spec.bindNull("vel", BigDecimal.class)
                        : spec.bind("vel", velocidad);
        spec.fetch().rowsUpdated().block();
    }

    @Test
    void devuelveLasMuestrasDelRangoOrdenadas() {
        UUID a = vehiculo("HIS001");
        UUID b = vehiculo("HIS002");
        // Insertadas desordenadas, dos fuera del rango.
        posicion(b, BASE.plusMinutes(2), new BigDecimal("10.0"));
        posicion(a, BASE.plusMinutes(5), new BigDecimal("20.0"));
        posicion(a, RANGO.desde().minusMinutes(1), new BigDecimal("30.0"));
        posicion(a, BASE, new BigDecimal("40.0"));
        posicion(b, RANGO.hasta(), new BigDecimal("50.0"));

        var muestras = adapter.muestras(RANGO).collectList().block();

        assertThat(muestras).hasSize(3);
        // Postgres ordena el uuid por bytes; UUID.compareTo de Java es con signo: se compara el
        // texto.
        assertThat(muestras)
                .isSortedAccordingTo(
                        Comparator.comparing((MuestraDePosicion m) -> m.vehicleId().toString())
                                .thenComparing(MuestraDePosicion::ts));
        assertThat(muestras)
                .extracting(m -> m.ts().toInstant())
                .doesNotContain(
                        RANGO.hasta().toInstant(), RANGO.desde().minusMinutes(1).toInstant());
    }

    @Test
    void conservaLaVelocidadNula() {
        posicion(vehiculo("HIS003"), BASE, null);

        var muestras = adapter.muestras(RANGO).collectList().block();

        assertThat(muestras).hasSize(1);
        assertThat(muestras.get(0).speedKmh()).isNull();
    }
}
