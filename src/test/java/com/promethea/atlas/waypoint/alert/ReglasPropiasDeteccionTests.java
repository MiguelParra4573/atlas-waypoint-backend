package com.promethea.atlas.waypoint.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.KafkaDePrueba;
import com.promethea.atlas.waypoint.RedisDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.alert.application.CambioDeRegla;
import com.promethea.atlas.waypoint.alert.application.CambioDeReglaPropia;
import com.promethea.atlas.waypoint.alert.application.DeteccionDeAlertas;
import com.promethea.atlas.waypoint.alert.application.DeteccionDeSinSenal;
import com.promethea.atlas.waypoint.alert.application.PosicionEvaluada;
import com.promethea.atlas.waypoint.alert.application.ReglasDeAlerta;
import com.promethea.atlas.waypoint.alert.application.ReglasPropias;
import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertStatus;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import com.promethea.atlas.waypoint.alert.infrastructure.persistence.AlertRepository;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.r2dbc.core.DatabaseClient;

/** Punta a punta de las reglas propias: base, Redis y tipo del vehículo reales. */
@Import({TestcontainersConfiguration.class, KafkaDePrueba.class, RedisDePrueba.class})
@SpringBootTest
class ReglasPropiasDeteccionTests {

    private static final OffsetDateTime INICIO = OffsetDateTime.parse("2026-12-15T10:00:00Z");

    @Autowired DeteccionDeAlertas deteccion;
    @Autowired DeteccionDeSinSenal sinSenal;
    @Autowired ReglasDeAlerta reglas;
    @Autowired ReglasPropias propias;
    @Autowired AlertRepository alertas;
    @Autowired DatabaseCleaner limpiador;
    @Autowired VehicleRepository vehiculos;
    @Autowired DatabaseClient db;
    @Autowired ReactiveStringRedisTemplate redis;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        reglas.invalidar();
        redis.execute(conexion -> conexion.serverCommands().flushAll()).blockLast();
    }

    @AfterEach
    void restaurar() {
        limpiador.limpiar();
        reglas.invalidar();
    }

    private UUID vehiculo(String placa, String tipo) {
        var fila = VehicleRows.conEstado(VehicleRows.nueva(placa, tipo, 100), VehicleStatus.ACTIVE);
        return Objects.requireNonNull(Objects.requireNonNull(vehiculos.save(fila).block()).id());
    }

    private static CambioDeReglaPropia motosA60(boolean activa) {
        return new CambioDeReglaPropia(
                "SPEEDING",
                "Motos",
                List.of("MOTORCYCLE"),
                new CambioDeRegla(activa, "HIGH", 3, null, 60, null));
    }

    private UUID crear(CambioDeReglaPropia cambio) {
        return Objects.requireNonNull(
                Objects.requireNonNull(propias.crear(cambio, null).block()).id());
    }

    private void apagarDeFabrica(String tipo, CambioDeRegla cambio) {
        reglas.actualizar(tipo, cambio, null).block();
    }

    private void tresLecturas(UUID vehiculo, double velocidad) {
        IntStream.range(0, 3)
                .forEach(
                        i ->
                                deteccion
                                        .evaluar(
                                                new PosicionEvaluada(
                                                        vehiculo,
                                                        INICIO.plusSeconds(i),
                                                        -12.05,
                                                        -77.04,
                                                        velocidad))
                                        .block());
    }

    private List<Alert> abiertas(UUID vehiculo, AlertType tipo) {
        return Objects.requireNonNull(
                alertas.findByVehicleIdOrderByTriggeredAtDesc(vehiculo)
                        .filter(a -> a.type() == tipo && a.status() != AlertStatus.RESOLVED)
                        .collectList()
                        .block());
    }

    @Test
    void laPropiaRigeAunqueLaDeFabricaEsteApagada() {
        UUID moto = vehiculo("PRO001", "MOTORCYCLE");
        UUID camion = vehiculo("PRO002", "TRUCK");
        apagarDeFabrica("SPEEDING", new CambioDeRegla(false, "LOW", 3, null, 90, null));
        crear(motosA60(true));

        tresLecturas(moto, 70);
        tresLecturas(camion, 120);

        assertThat(abiertas(moto, AlertType.SPEEDING))
                .singleElement()
                .extracting(Alert::severity)
                .isEqualTo(AlertSeverity.HIGH);
        assertThat(abiertas(camion, AlertType.SPEEDING)).isEmpty();
    }

    @Test
    void alDesactivarOBorrarVuelveLaDeFabrica() {
        UUID moto = vehiculo("PRO003", "MOTORCYCLE");
        UUID id = crear(motosA60(true));

        propias.editar(id, motosA60(false), null).block();
        tresLecturas(moto, 70);
        assertThat(abiertas(moto, AlertType.SPEEDING)).isEmpty();

        propias.editar(id, motosA60(true), null).block();
        tresLecturas(moto, 70);
        assertThat(abiertas(moto, AlertType.SPEEDING)).hasSize(1);

        propias.borrar(id).block();
        // 70 no excede los 90 de fábrica: la alerta abierta cesa.
        tresLecturas(moto, 70);
        assertThat(abiertas(moto, AlertType.SPEEDING)).isEmpty();
        tresLecturas(moto, 100);
        assertThat(abiertas(moto, AlertType.SPEEDING))
                .singleElement()
                .extracting(Alert::severity)
                .isEqualTo(AlertSeverity.MEDIUM);
    }

    @Test
    void elBarridoUsaElUmbralDeLaReglaDeCadaVehiculo() {
        UUID moto = vehiculo("PRO004", "MOTORCYCLE");
        UUID camion = vehiculo("PRO005", "TRUCK");
        apagarDeFabrica("NO_SIGNAL", new CambioDeRegla(false, "LOW", null, null, null, 60));
        crear(
                new CambioDeReglaPropia(
                        "NO_SIGNAL",
                        "Motos calladas",
                        List.of("MOTORCYCLE"),
                        new CambioDeRegla(true, "HIGH", null, null, null, 600)));
        posicionHace(moto, 900);
        posicionHace(camion, 900);

        sinSenal.barrer().block();

        assertThat(abiertas(moto, AlertType.NO_SIGNAL))
                .singleElement()
                .extracting(Alert::severity)
                .isEqualTo(AlertSeverity.HIGH);
        assertThat(abiertas(camion, AlertType.NO_SIGNAL)).isEmpty();
    }

    @Test
    void elListadoLeeLosTiposDeLaBase() {
        crear(motosA60(true));

        assertThat(reglas.todas().filter(r -> !r.deFabrica()).collectList().block())
                .singleElement()
                .extracting(ReglaDeAlerta::vehicleTypes)
                .isEqualTo(List.of("MOTORCYCLE"));
    }

    private void posicionHace(UUID vehiculo, long segundos) {
        db.sql(
                        "INSERT INTO position (vehicle_id, ts, lat, lon) VALUES (:v, :ts, -12.0,"
                                + " -77.0)")
                .bind("v", vehiculo)
                .bind("ts", OffsetDateTime.now().minusSeconds(segundos))
                .then()
                .block();
    }
}
