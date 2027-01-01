package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.PsqlDelContenedor;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Los scripts de datos de mapa de {@code deploy/scripts} con el psql del contenedor. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class ZonasDeEjemploScriptTests {

    @Autowired PostgreSQLContainer postgres;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;

    @BeforeEach
    void limpiar() {
        limpiador.limpiar();
    }

    @Test
    void creaLasZonasQueFaltanSinTocarLasDemasYSePuedeRepetir() throws Exception {
        geocerca("Quito Norte", "OTHER");
        geocerca("Quito Sur", "RISK");
        geocerca("Mi zona", "OTHER");
        geocerca("Parque Bicentenario", "DEPOT");

        ejecutar("zonas-de-ejemplo.sql");
        ejecutar("zonas-de-ejemplo.sql");

        // Las 3 propias (una se llama como una de ejemplo, además de las 2 de Quito) y las 7 que
        // faltaban: «Centro Histórico» no existía y el script no la crea.
        assertThat(contar("geofence")).isEqualTo(11);
        assertThat(contar("geofence WHERE name = 'Centro Histórico'")).isZero();
        assertThat(contar("geofence WHERE name = 'Quito Norte' AND purpose = 'DELIVERY'"))
                .isEqualTo(1);
        // Un propósito puesto a mano no se pisa.
        assertThat(contar("geofence WHERE name = 'Quito Sur' AND purpose = 'RISK'")).isEqualTo(1);
        assertThat(contar("geofence WHERE name = 'Mi zona' AND purpose = 'OTHER'")).isEqualTo(1);
        assertThat(
                        contar(
                                "geofence WHERE name = 'Parque Bicentenario' AND purpose = 'DEPOT'"
                                        + " AND polygon = '[]'"))
                .isEqualTo(1);
        assertThat(contar("geofence WHERE fleet_wide")).isZero();
        assertThat(contar("vehicle_geofence")).isZero();
    }

    @Test
    void laSemillaPoneElPropositoDeCadaZona() throws Exception {
        ejecutar("semilla-quito.sql");

        assertThat(contar("geofence")).isEqualTo(11);
        assertThat(contar("geofence WHERE purpose = 'DELIVERY'")).isEqualTo(5);
        assertThat(contar("geofence WHERE purpose = 'SLOW_ZONE'")).isEqualTo(3);
        assertThat(contar("geofence WHERE purpose IN ('RISK', 'DEPOT', 'OTHER')")).isEqualTo(3);
    }

    @Test
    void actualizarSubeSoloLosRadiosCortosDeLosPuntosDeLaSemilla() throws Exception {
        punto("La Carolina", -0.1826, -78.4847, 200);
        punto("El Inca", -0.1470, -78.4800, 300);
        punto("La Mariscal", -0.3000, -78.6000, 50);
        punto("Mi bodega", -0.2000, -78.5000, 50);

        ejecutar("actualizar-mapa-quito.sql");
        ejecutar("actualizar-mapa-quito.sql");

        assertThat(contar("location")).isEqualTo(4);
        assertThat(contar("location WHERE name = 'La Carolina' AND radius_m = 250")).isEqualTo(1);
        assertThat(contar("location WHERE name = 'El Inca' AND radius_m = 300")).isEqualTo(1);
        // Ni el homónimo en otro lugar ni el punto propio son de la semilla.
        assertThat(contar("location WHERE radius_m = 50")).isEqualTo(2);
    }

    @Test
    void cargaLosSemaforosSoloEnLasRutasDelMapaYSePuedeRepetir() throws Exception {
        ejecutar("semilla-quito.sql");
        long todos = contar("route_traffic_light");
        assertThat(
                        contar(
                                "route r WHERE EXISTS (SELECT 1 FROM route_traffic_light t"
                                        + " WHERE t.route_id = r.id)"))
                .isEqualTo(30);

        // Uno borrado vuelve, uno que sobra se va y una ruta editada a mano no se toca.
        sql("DELETE FROM route_traffic_light WHERE route_id = " + ruta("Quito Ruta 01"));
        sql(
                "INSERT INTO route_traffic_light (route_id, distance_m) VALUES ("
                        + ruta("Quito Ruta 02")
                        + ", 0.5)");
        sql("DELETE FROM route_point WHERE seq = 2 AND route_id = " + ruta("Quito Ruta 03"));
        sql("DELETE FROM route_traffic_light WHERE route_id = " + ruta("Quito Ruta 03"));
        ejecutar("semaforos-quito.sql");
        ejecutar("semaforos-quito.sql");

        assertThat(contar("route_traffic_light WHERE route_id = " + ruta("Quito Ruta 03")))
                .isZero();
        assertThat(contar("route_traffic_light WHERE distance_m = 0.5")).isZero();

        ejecutar("actualizar-mapa-quito.sql");
        assertThat(contar("route_traffic_light")).isEqualTo(todos);
    }

    private static String ruta(String nombre) {
        return "(SELECT id FROM route WHERE name = '" + nombre + "')";
    }

    private void sql(String sentencia) {
        db.sql(sentencia).fetch().rowsUpdated().block();
    }

    private void punto(String nombre, double lat, double lon, int radio) {
        db.sql("INSERT INTO location (name, lat, lon, radius_m) VALUES (:n, :lat, :lon, :r)")
                .bind("n", nombre)
                .bind("lat", lat)
                .bind("lon", lon)
                .bind("r", radio)
                .fetch()
                .rowsUpdated()
                .block();
    }

    private void geocerca(String nombre, String proposito) {
        db.sql("INSERT INTO geofence (name, polygon, purpose) VALUES (:n, '[]', :p)")
                .bind("n", nombre)
                .bind("p", proposito)
                .fetch()
                .rowsUpdated()
                .block();
    }

    private void ejecutar(String script) throws Exception {
        for (String archivo :
                new String[] {"datos-mapa-quito.sql", "semaforos-quito.sql", script}) {
            PsqlDelContenedor.copiar(
                    postgres, Path.of("deploy/scripts", archivo), "/tmp/mapa/" + archivo);
        }
        var resultado = PsqlDelContenedor.ejecutar(postgres, "/tmp/mapa/" + script);
        assertThat(resultado.getExitCode()).as(resultado.getStderr()).isZero();
    }

    private long contar(String desde) {
        return db.sql("SELECT count(*) AS total FROM " + desde)
                .map(fila -> fila.get("total", Long.class))
                .one()
                .block();
    }
}
