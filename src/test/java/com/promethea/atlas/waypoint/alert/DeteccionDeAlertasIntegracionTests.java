package com.promethea.atlas.waypoint.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.KafkaDePrueba;
import com.promethea.atlas.waypoint.RedisDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.alert.application.DeteccionDeAlertas;
import com.promethea.atlas.waypoint.alert.application.PosicionEvaluada;
import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertStatus;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.infrastructure.persistence.AlertRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.r2dbc.core.DatabaseClient;

/**
 * Punta a punta del motor: las posiciones entran a {@link DeteccionDeAlertas} y las alertas quedan
 * en Postgres, con Redis real para las ventanas y Kafka embebido para la publicación. Las
 * severidades y umbrales se fijan aquí porque la configuración de producción los deja sin decidir
 * (G-WPT-034, 035, 006).
 */
@Import({TestcontainersConfiguration.class, KafkaDePrueba.class, RedisDePrueba.class})
@SpringBootTest(
        properties = {
            "waypoint.alertas.lecturas-de-exceso=3",
            "waypoint.alertas.limite-global-kmh=80",
            "waypoint.alertas.parada-minima=10m",
            "waypoint.alertas.severidades[SPEEDING]=HIGH",
            "waypoint.alertas.severidades[GEOFENCE_EXIT]=MEDIUM",
            "waypoint.alertas.severidades[LONG_STOP]=LOW",
            "waypoint.alertas.severidades[DELIVERY_DELAYED]=MEDIUM"
        })
class DeteccionDeAlertasIntegracionTests {

    private static final OffsetDateTime INICIO = OffsetDateTime.parse("2026-12-15T10:00:00Z");

    /** Un cuadrado de 0,01 grados de lado; el punto (-11.995, -76.995) cae dentro. */
    private static final String CUADRADO =
            "[{\"lat\":-12.00,\"lon\":-77.00},{\"lat\":-12.00,\"lon\":-76.99},"
                    + "{\"lat\":-11.99,\"lon\":-76.99},{\"lat\":-11.99,\"lon\":-77.00}]";

    @Autowired DeteccionDeAlertas deteccion;

    @Autowired AlertRepository alertas;

    @Autowired DatabaseCleaner limpiador;

    @Autowired VehicleRepository vehiculos;

    @Autowired DatabaseClient db;

    @Autowired ReactiveStringRedisTemplate redis;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        redis.execute(conexion -> conexion.serverCommands().flushAll()).blockLast();
    }

    private UUID vehiculo(String placa) {
        return Objects.requireNonNull(
                Objects.requireNonNull(
                                vehiculos.save(VehicleRows.nueva(placa, "TRUCK", 5000)).block())
                        .id());
    }

    private void evaluar(UUID vehicleId, int minutos, double lat, double lon, double velocidad) {
        deteccion
                .evaluar(
                        new PosicionEvaluada(
                                vehicleId, INICIO.plusMinutes(minutos), lat, lon, velocidad))
                .block();
    }

    private List<Alert> deTipo(UUID vehicleId, AlertType tipo) {
        return Objects.requireNonNull(
                alertas.findByVehicleIdOrderByTriggeredAtDesc(vehicleId)
                        .filter(alerta -> alerta.type() == tipo)
                        .collectList()
                        .block());
    }

    private void veinteExcesos(UUID vehicleId, int desdeMinuto) {
        IntStream.range(0, 20)
                .forEach(i -> evaluar(vehicleId, desdeMinuto + i, -12.05, -77.04, 100));
    }

    @Test
    void veinteLecturasDeExcesoDejanUnaFila() {
        UUID vehicleId = vehiculo("INT001");

        veinteExcesos(vehicleId, 0);

        List<Alert> filas = deTipo(vehicleId, AlertType.SPEEDING);
        assertThat(filas).hasSize(1);
        Alert alerta = filas.get(0);
        assertThat(alerta.status()).isEqualTo(AlertStatus.ACTIVE);
        assertThat(alerta.lastSeenAt()).isAfter(alerta.triggeredAt());
    }

    @Test
    void unEpisodioNuevoTrasResolverCreaOtraAlerta() {
        UUID vehicleId = vehiculo("INT002");
        veinteExcesos(vehicleId, 0);
        Alert primera = deTipo(vehicleId, AlertType.SPEEDING).get(0);
        alertas.save(primera.resuelta(OffsetDateTime.now())).block();
        // el contador de Redis ya pasó de N: el siguiente exceso abre un episodio nuevo
        veinteExcesos(vehicleId, 60);

        List<Alert> filas = deTipo(vehicleId, AlertType.SPEEDING);
        assertThat(filas).hasSize(2);
        assertThat(filas)
                .extracting(Alert::status)
                .containsExactlyInAnyOrder(AlertStatus.RESOLVED, AlertStatus.ACTIVE);
    }

    @Test
    void cadaTipoDeAlertaDeLasLecturasCreaUnaAlerta() {
        UUID rapido = vehiculo("INT101");
        UUID fugitivo = vehiculo("INT102");
        UUID parado = vehiculo("INT103");
        UUID demorado = vehiculo("INT104");
        UUID punto = locationId();
        UUID geocerca = geocerca();
        db.sql("INSERT INTO vehicle_geofence (vehicle_id, geofence_id) VALUES (:v, :g)")
                .bind("v", fugitivo)
                .bind("g", geocerca)
                .fetch()
                .rowsUpdated()
                .block();
        entregaRetrasada(demorado, punto);

        veinteExcesos(rapido, 0);
        evaluar(fugitivo, 0, -10.0, -75.0, 40);
        evaluar(parado, 0, -9.0, -74.0, 0);
        evaluar(parado, 11, -9.0, -74.0, 0);
        evaluar(demorado, 0, -12.0, -77.0, 40);

        assertThat(deTipo(rapido, AlertType.SPEEDING)).hasSize(1);
        assertThat(deTipo(fugitivo, AlertType.GEOFENCE_EXIT)).hasSize(1);
        assertThat(deTipo(parado, AlertType.LONG_STOP)).hasSize(1);
        assertThat(deTipo(demorado, AlertType.DELIVERY_DELAYED)).hasSize(1);
    }

    @Test
    void soloLasDeEntregaTienenDeliveryId() {
        UUID rapido = vehiculo("INT201");
        UUID demorado = vehiculo("INT202");
        UUID punto = locationId();
        UUID entrega = entregaRetrasada(demorado, punto);

        veinteExcesos(rapido, 0);
        evaluar(demorado, 0, -12.0, -77.0, 40);

        assertThat(deTipo(rapido, AlertType.SPEEDING))
                .singleElement()
                .satisfies(alerta -> assertThat(alerta.deliveryId()).isNull());
        assertThat(deTipo(demorado, AlertType.DELIVERY_DELAYED))
                .singleElement()
                .satisfies(alerta -> assertThat(alerta.deliveryId()).isEqualTo(entrega));
    }

    private UUID locationId() {
        return Objects.requireNonNull(
                db.sql(
                                "INSERT INTO location (name, lat, lon, radius_m) VALUES ('Almacén',"
                                        + " -12.0, -77.0, 100) RETURNING id")
                        .map(fila -> fila.get("id", UUID.class))
                        .one()
                        .block());
    }

    private UUID geocerca() {
        return Objects.requireNonNull(
                db.sql(
                                "INSERT INTO geofence (name, polygon, active) VALUES ('Centro',"
                                        + " :poligono, true) RETURNING id")
                        .bind("poligono", CUADRADO)
                        .map(fila -> fila.get("id", UUID.class))
                        .one()
                        .block());
    }

    private UUID entregaRetrasada(UUID vehicleId, UUID punto) {
        return Objects.requireNonNull(
                db.sql(
                                """
                                INSERT INTO delivery (vehicle_id, origin_location_id,
                                    destination_location_id, planned_start, planned_end, status)
                                VALUES (:vehiculo, :punto, :punto, TIMESTAMPTZ '2026-12-14T00:00:00Z',
                                    TIMESTAMPTZ '2026-12-15T06:00:00Z', 'IN_TRANSIT') RETURNING id
                                """)
                        .bind("vehiculo", vehicleId)
                        .bind("punto", punto)
                        .map(fila -> fila.get("id", UUID.class))
                        .one()
                        .block());
    }
}
