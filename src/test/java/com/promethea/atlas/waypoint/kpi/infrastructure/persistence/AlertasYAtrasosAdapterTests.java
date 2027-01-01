package com.promethea.atlas.waypoint.kpi.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.kpi.domain.RangoDeKpis;
import com.promethea.atlas.waypoint.kpi.domain.ResumenDeAlertas;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;

/** Los indicadores de alertas y de atrasos contra un Postgres real. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class AlertasYAtrasosAdapterTests {

    private static final OffsetDateTime BASE = OffsetDateTime.parse("2026-12-15T10:00:00Z");
    private static final RangoDeKpis RANGO =
            new RangoDeKpis(
                    OffsetDateTime.parse("2026-12-15T00:00:00Z"),
                    OffsetDateTime.parse("2026-12-16T00:00:00Z"));

    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired AlertasDelRangoAdapter alertas;
    @Autowired EntregasAtrasadasAdapter atrasadas;

    @BeforeEach
    void limpiar() {
        limpiador.limpiar();
    }

    private void alerta(String tipo, OffsetDateTime abierta, @Nullable OffsetDateTime reconocida) {
        UUID vehiculo =
                db.sql(
                                "INSERT INTO vehicle (plate, type, status) VALUES ('T' ||"
                                        + " substr(gen_random_uuid()::text, 1, 6), 'VAN', 'IDLE')"
                                        + " RETURNING id")
                        .mapValue(UUID.class)
                        .one()
                        .block();
        var sentencia =
                db.sql(
                                """
                                INSERT INTO alert (vehicle_id, type, severity, status, triggered_at,
                                                   last_seen_at, resolved_at, acknowledged_at)
                                VALUES (:v, :tipo, 'MEDIUM', 'RESOLVED', :abierta, :abierta, :abierta,
                                        :reconocida)
                                """)
                        .bind("v", vehiculo)
                        .bind("tipo", tipo)
                        .bind("abierta", abierta);
        (reconocida == null
                        ? sentencia.bindNull("reconocida", OffsetDateTime.class)
                        : sentencia.bind("reconocida", reconocida))
                .then()
                .block();
    }

    @Test
    void cuentaPorTipoYPromediaSoloLasReconocidas() {
        alerta("SPEEDING", BASE, BASE.plusMinutes(10));
        alerta("SPEEDING", BASE, BASE.plusMinutes(20));
        alerta("GEOFENCE_EXIT", BASE, null);
        alerta("SPEEDING", RANGO.hasta(), RANGO.hasta().plusHours(5));

        assertThat(alertas.resumen(RANGO).block()).isEqualTo(new ResumenDeAlertas(2, 1, 15.0));
    }

    @Test
    void sinAlertasElTiempoEsNuloYNoCero() {
        assertThat(alertas.resumen(RANGO).block()).isEqualTo(new ResumenDeAlertas(0, 0, null));
    }

    @Test
    void soloCuentaLasEntregasAtrasadas() {
        UUID lugar =
                db.sql(
                                "INSERT INTO location (name, lat, lon) VALUES ('Bodega', 4.7,"
                                        + " -74.0) RETURNING id")
                        .mapValue(UUID.class)
                        .one()
                        .block();
        for (String estado : new String[] {"DELAYED", "DELAYED", "IN_TRANSIT"}) {
            db.sql(
                            """
                            INSERT INTO delivery (origin_location_id, destination_location_id,
                                                  planned_start, planned_end, status)
                            VALUES (:l, :l, :inicio, :fin, :estado)
                            """)
                    .bind("l", lugar)
                    .bind("inicio", BASE.minusHours(2))
                    .bind("fin", BASE)
                    .bind("estado", estado)
                    .then()
                    .block();
        }

        assertThat(atrasadas.contar().block()).isEqualTo(2);
    }
}
