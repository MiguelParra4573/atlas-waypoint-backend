package com.promethea.atlas.waypoint.kpi.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;

/** El KPI 4 contra un Postgres real. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class FlotaOperativaAdapterTests {

    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired FlotaOperativaAdapter adapter;

    @BeforeEach
    void limpiar() {
        limpiador.limpiar();
    }

    private void vehiculo(String placa, String estado) {
        db.sql("INSERT INTO vehicle (plate, type, status) VALUES (:placa, 'VAN', :estado)")
                .bind("placa", placa)
                .bind("estado", estado)
                .fetch()
                .rowsUpdated()
                .block();
    }

    @Test
    void findOperativosExcluyeLosRetirados() {
        vehiculo("KPI001", "ACTIVE");
        vehiculo("KPI002", "ACTIVE");
        vehiculo("KPI003", "IDLE");
        vehiculo("KPI004", "DECOMMISSIONED");

        var resultado = adapter.utilizacion().block();

        assertThat(resultado).isNotNull();
        assertThat(resultado.enUso()).isEqualTo(2);
        assertThat(resultado.operativos()).isEqualTo(3);
    }

    @Test
    void sinVehiculosDevuelveCeros() {
        var resultado = adapter.utilizacion().block();

        assertThat(resultado).isNotNull();
        assertThat(resultado.enUso()).isZero();
        assertThat(resultado.operativos()).isZero();
    }
}
