package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.PaquetesDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.alert.application.PosicionEvaluada;
import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.time.LocalDate;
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

/** El adaptador contra Postgres real. Las filas se insertan con SQL: se prueba la consulta. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class EntregasVigiladasAdapterTests {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 15);
    private static final OffsetDateTime MEDIODIA = OffsetDateTime.parse("2026-12-15T17:00:00Z");

    @Autowired EntregasVigiladasAdapter adaptador;

    @Autowired DatabaseClient db;

    @Autowired VehicleRepository vehiculos;

    @Autowired DatabaseCleaner limpiador;

    UUID vehicleId;
    UUID origen;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        vehicleId =
                Objects.requireNonNull(
                        Objects.requireNonNull(
                                        vehiculos
                                                .save(VehicleRows.nueva("ALR001", "TRUCK", 5000))
                                                .block())
                                .id());
        origen = punto("Almacén", -12.0, -77.0, 100, true);
    }

    private UUID punto(String nombre, double lat, double lon, int radio, boolean activo) {
        return Objects.requireNonNull(
                db.sql(
                                """
                                INSERT INTO location (name, lat, lon, radius_m, active)
                                VALUES (:nombre, :lat, :lon, :radio, :activo) RETURNING id
                                """)
                        .bind("nombre", nombre)
                        .bind("lat", lat)
                        .bind("lon", lon)
                        .bind("radio", radio)
                        .bind("activo", activo)
                        .map(fila -> fila.get("id", UUID.class))
                        .one()
                        .block());
    }

    private UUID entrega(String estado, String finPlanificado) {
        return Objects.requireNonNull(
                db.sql(
                                """
                                INSERT INTO delivery (vehicle_id, origin_location_id,
                                    destination_location_id, planned_start, planned_end, status)
                                VALUES (:vehiculo, :origen, :origen, TIMESTAMPTZ '2026-12-14T00:00:00Z',
                                    CAST(:fin AS timestamptz), :estado) RETURNING id
                                """)
                        .bind("vehiculo", vehicleId)
                        .bind("origen", origen)
                        .bind("fin", finPlanificado)
                        .bind("estado", estado)
                        .map(fila -> fila.get("id", UUID.class))
                        .one()
                        .block());
    }

    @Test
    void devuelveLaEntregaActivaDelVehiculo() {
        entrega("DELIVERED", "2026-12-14T06:00:00Z");
        UUID enCurso = entrega("IN_TRANSIT", "2026-12-15T06:00:00Z");

        StepVerifier.create(adaptador.activaDe(vehicleId))
                .assertNext(
                        activa -> {
                            assertThat(activa.deliveryId()).isEqualTo(enCurso);
                            assertThat(activa.entregada()).isFalse();
                            assertThat(activa.plannedEnd().toInstant())
                                    .isEqualTo(java.time.Instant.parse("2026-12-15T06:00:00Z"));
                        })
                .verifyComplete();
    }

    @Test
    void sinEntregaActivaDevuelveVacio() {
        entrega("DELIVERED", "2026-12-14T06:00:00Z");

        StepVerifier.create(adaptador.activaDe(vehicleId)).verifyComplete();
    }

    @Test
    void unPaqueteEnCursoNoEsLaEntregaVigilada() {
        PaquetesDePrueba.guardar(
                db, vehicleId, HOY, "IN_PROGRESS", "IN_TRANSIT", "2026-12-15T06:00:00Z");

        StepVerifier.create(adaptador.activaDe(vehicleId)).verifyComplete();
    }

    /** Su ubicación solo evita LONG_STOP al vehículo que la visita, y solo ese día. */
    @Test
    void laParadaDeUnaJornadaSoloCubreASuVehiculoEseDia() {
        PaquetesDePrueba.guardar(
                db, vehicleId, HOY, "IN_PROGRESS", "IN_TRANSIT", "2026-12-15T23:00:00Z");
        var parada = PaquetesDePrueba.LUGAR;
        // 21:00 en Quito del día 15: en UTC ya es 16.
        var noche = OffsetDateTime.parse("2026-12-16T02:00:00Z");

        StepVerifier.create(adaptador.puntosCercanos(en(vehicleId, noche, parada)))
                .assertNext(punto -> assertThat(punto.centro()).isEqualTo(parada))
                .verifyComplete();
        StepVerifier.create(adaptador.puntosCercanos(en(UUID.randomUUID(), noche, parada)))
                .verifyComplete();
        StepVerifier.create(adaptador.puntosCercanos(en(vehicleId, noche.plusDays(1), parada)))
                .verifyComplete();
    }

    @Test
    void unBorradorNoCubreAlVehiculo() {
        PaquetesDePrueba.guardar(db, vehicleId, HOY, "DRAFT", "PENDING", "2026-12-15T23:00:00Z");

        StepVerifier.create(
                        adaptador.puntosCercanos(en(vehicleId, MEDIODIA, PaquetesDePrueba.LUGAR)))
                .verifyComplete();
    }

    private static PosicionEvaluada en(UUID vehiculo, OffsetDateTime ts, PuntoGeo punto) {
        return new PosicionEvaluada(vehiculo, ts, punto.lat(), punto.lon(), 0d);
    }

    /** El radio máximo es de 5 km: un punto así, visto casi desde su borde, tiene que entrar. */
    @Test
    void puntosCercanosAlcanzaElBordeDelRadioMaximo() {
        punto("Al este", -12.0, -76.5, 5000, true);
        punto("Al norte", -11.5, -77.0, 5000, true);

        StepVerifier.create(
                        adaptador.puntosCercanos(
                                en(vehicleId, MEDIODIA, new PuntoGeo(-12.0, -76.5459))))
                .assertNext(
                        punto -> assertThat(punto.cubre(new PuntoGeo(-12.0, -76.5459))).isTrue())
                .verifyComplete();
        StepVerifier.create(
                        adaptador.puntosCercanos(
                                en(vehicleId, MEDIODIA, new PuntoGeo(-11.5449, -77.0))))
                .assertNext(
                        punto -> assertThat(punto.cubre(new PuntoGeo(-11.5449, -77.0))).isTrue())
                .verifyComplete();
    }

    @Test
    void puntosCercanosTraeSoloLosActivosDeLaZonaConSuRadio() {
        punto("Apagado", -12.0, -77.0, 250, false);
        punto("Lejos", -13.0, -77.0, 250, true);

        StepVerifier.create(
                        adaptador.puntosCercanos(
                                en(vehicleId, MEDIODIA, new PuntoGeo(-12.01, -77.01))))
                .assertNext(
                        activo -> {
                            assertThat(activo.radioM()).isEqualTo(100);
                            assertThat(activo.centro().lat()).isEqualTo(-12.0);
                            assertThat(activo.centro().lon()).isEqualTo(-77.0);
                        })
                .verifyComplete();
    }
}
