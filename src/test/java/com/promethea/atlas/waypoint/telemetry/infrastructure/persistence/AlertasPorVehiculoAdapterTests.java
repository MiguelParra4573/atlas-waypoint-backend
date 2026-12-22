package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.telemetry.application.AlertaDelVehiculo;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.test.StepVerifier;

/** La lectura de alertas del panel contra Postgres real. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class AlertasPorVehiculoAdapterTests {

    @Autowired AlertasPorVehiculoAdapter adaptador;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;

    @BeforeEach
    void limpiar() {
        limpiador.limpiar();
    }

    private UUID vehiculo(String placa) {
        return db.sql(
                        "INSERT INTO vehicle (plate, type) VALUES ('"
                                + placa
                                + "','VAN') RETURNING id")
                .map(f -> f.get(0, UUID.class))
                .one()
                .block();
    }

    private void alerta(UUID vehiculo, String tipo, String estado, int horasAtras) {
        db.sql(
                        "INSERT INTO alert (vehicle_id, type, severity, status, triggered_at,"
                                + " last_seen_at) VALUES ('"
                                + vehiculo
                                + "','"
                                + tipo
                                + "','HIGH','"
                                + estado
                                + "', now() - interval '"
                                + horasAtras
                                + " hours', now())")
                .fetch()
                .rowsUpdated()
                .block();
    }

    @Test
    void ordenadasDeLaMasNuevaALaMasVieja() {
        UUID mio = vehiculo("ALE001");
        UUID otro = vehiculo("ALE002");
        alerta(mio, "SPEEDING", "RESOLVED", 5);
        alerta(mio, "SPEEDING", "ACTIVE", 1);
        alerta(mio, "LONG_STOP", "ACKNOWLEDGED", 3);
        alerta(otro, "SPEEDING", "ACTIVE", 2);

        List<AlertaDelVehiculo> lista = adaptador.delVehiculo(mio).collectList().block();

        assertThat(lista)
                .extracting(AlertaDelVehiculo::status)
                .containsExactly("ACTIVE", "ACKNOWLEDGED", "RESOLVED");
    }

    @Test
    void sinAlertasDaVacio() {
        StepVerifier.create(adaptador.delVehiculo(vehiculo("ALE003"))).verifyComplete();
    }
}
