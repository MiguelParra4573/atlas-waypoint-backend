package com.promethea.atlas.waypoint.kpi.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.PaquetesDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.kpi.domain.RangoDeKpis;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;

/** El KPI 1 contra un Postgres real. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class EntregasCerradasAdapterTests {

    private static final OffsetDateTime BASE = OffsetDateTime.parse("2026-12-15T10:00:00Z");
    private static final RangoDeKpis RANGO =
            new RangoDeKpis(
                    OffsetDateTime.parse("2026-12-15T00:00:00Z"),
                    OffsetDateTime.parse("2026-12-16T00:00:00Z"));

    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired EntregasCerradasAdapter adapter;

    private UUID ubicacion;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        ubicacion =
                db.sql(
                                "INSERT INTO location (name, lat, lon) VALUES ('Bodega', 4.7,"
                                        + " -74.0) RETURNING id")
                        .map((fila, meta) -> fila.get("id", UUID.class))
                        .one()
                        .block();
    }

    private void entrega(
            String estado, OffsetDateTime finPlaneado, @Nullable OffsetDateTime llegada) {
        var spec =
                db.sql(
                                """
                                INSERT INTO delivery (origin_location_id, destination_location_id,
                                                      planned_start, planned_end, status, actual_arrival_at)
                                VALUES (:loc, :loc, :inicio, :fin, :estado, :llegada)
                                """)
                        .bind("loc", ubicacion)
                        .bind("inicio", finPlaneado.minusHours(2))
                        .bind("fin", finPlaneado)
                        .bind("estado", estado);
        spec =
                llegada == null
                        ? spec.bindNull("llegada", OffsetDateTime.class)
                        : spec.bind("llegada", llegada);
        spec.fetch().rowsUpdated().block();
    }

    @Test
    void calculaElCumplimientoDeEntregas() {
        entrega("DELIVERED", BASE, BASE.minusMinutes(5));
        entrega("DELIVERED", BASE, BASE);
        // Pasó por DELAYED y llegó después de planned_end: cerrada, pero no a tiempo.
        entrega("DELIVERED", BASE, BASE.plusMinutes(20));

        var resultado = adapter.cumplimiento(RANGO).block();

        assertThat(resultado).isNotNull();
        assertThat(resultado.aTiempo()).isEqualTo(2);
        assertThat(resultado.cerradas()).isEqualTo(3);
    }

    @Test
    void ignoraLasAbiertasYLasDeFueraDelRango() {
        entrega("IN_TRANSIT", BASE, null);
        entrega("DELIVERED", RANGO.desde().minusHours(5), RANGO.desde().minusHours(6));

        var resultado = adapter.cumplimiento(RANGO).block();

        assertThat(resultado).isNotNull();
        assertThat(resultado.cerradas()).isZero();
    }

    /** Un paquete entregado es una entrega más; su llegada es la de la parada. */
    @Test
    void cuentaLosPaquetesEntregadosYNoLosAbiertos() {
        UUID vehiculo =
                db.sql(
                                "INSERT INTO vehicle (plate, type) VALUES ('KPI001', 'VAN')"
                                        + " RETURNING id")
                        .mapValue(UUID.class)
                        .one()
                        .block();
        UUID entregado = paquete(vehiculo, LocalDate.of(2026, 12, 15), "DELIVERED");
        paquete(vehiculo, LocalDate.of(2026, 12, 16), "PENDING");
        db.sql("UPDATE delivery SET actual_arrival_at = :llegada WHERE id = :id")
                .bind("llegada", BASE)
                .bind("id", entregado)
                .then()
                .block();

        var resultado = adapter.cumplimiento(RANGO).block();

        assertThat(resultado).isNotNull();
        assertThat(resultado.aTiempo()).isEqualTo(1);
        assertThat(resultado.cerradas()).isEqualTo(1);
    }

    private UUID paquete(UUID vehiculo, LocalDate fecha, String estado) {
        return PaquetesDePrueba.guardar(
                db, vehiculo, fecha, "CONFIRMED", estado, fecha + "T23:00:00Z");
    }

    @Test
    void sinEntregasDevuelveCeros() {
        var resultado = adapter.cumplimiento(RANGO).block();

        assertThat(resultado).isNotNull();
        assertThat(resultado.aTiempo()).isZero();
        assertThat(resultado.cerradas()).isZero();
    }
}
