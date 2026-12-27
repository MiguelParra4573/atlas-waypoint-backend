package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Filtros de {@code GET /vehicles}: estado, tipo, exención vigente y placa. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class VehicleFiltrosTests {

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        LocalDate hoy = LocalDate.now(ZoneId.of("America/Guayaquil"));
        vehiculo("PAA-0001", "TRUCK", "IDLE", false, null);
        vehiculo("PBB-0002", "VAN", "IDLE", true, null);
        vehiculo("PCC-0003", "VAN", "MAINTENANCE", true, hoy);
        vehiculo("PDD-0004", "TRUCK", "ACTIVE", true, hoy.minusDays(1));
        vehiculo("PEE-0005", "VAN", "DECOMMISSIONED", true, null);
    }

    @Test
    void sinParametrosSonLosOperativosPorPlaca() {
        assertThat(placas("")).containsExactly("PAA-0001", "PBB-0002", "PCC-0003", "PDD-0004");
        assertThat(placas("status=all&picoPlacaExempt=all&type=")).isEqualTo(placas(""));
    }

    @Test
    void cadaFiltroPorSeparado() {
        assertThat(placas("status=DECOMMISSIONED")).containsExactly("PEE-0005");
        assertThat(placas("type=VAN")).containsExactly("PBB-0002", "PCC-0003");
        assertThat(placas("q=pbb0002")).containsExactly("PBB-0002");
        assertThat(placas("q=cc-00")).containsExactly("PCC-0003");
    }

    @Test
    void laExencionVigenteIncluyeElUltimoDiaYNoLaVencida() {
        assertThat(placas("picoPlacaExempt=true")).containsExactly("PBB-0002", "PCC-0003");
        assertThat(placas("picoPlacaExempt=false")).containsExactly("PAA-0001", "PDD-0004");
    }

    @Test
    void losFiltrosSeCombinanConTotalYPaginacion() {
        VehiclePageResponse segunda =
                listar("type=VAN&picoPlacaExempt=true&q=p&status=all&size=1&page=1");

        assertThat(segunda.total()).isEqualTo(2);
        assertThat(segunda.items()).extracting(VehicleResponse::plate).containsExactly("PCC-0003");
        assertThat(listar("type=TRUCK&status=IDLE&picoPlacaExempt=true").total()).isZero();
    }

    @Test
    void losComodinesSonTextoCorriente() {
        assertThat(placas("q=%")).isEmpty();
        assertThat(placas("q=_")).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
        "status=VOLANDO, status",
        "type=NAVE, type",
        "picoPlacaExempt=quizas, picoPlacaExempt"
    })
    void unValorNoValidoDevuelve422ConElCampo(String consulta, String campo) {
        client.get()
                .uri("/vehicles?" + consulta)
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo(campo);
    }

    private List<String> placas(String consulta) {
        return listar(consulta).items().stream().map(VehicleResponse::plate).toList();
    }

    private VehiclePageResponse listar(String consulta) {
        return Objects.requireNonNull(
                client.get()
                        .uri("/vehicles?" + consulta)
                        .exchange()
                        .expectStatus()
                        .isOk()
                        .expectBody(VehiclePageResponse.class)
                        .returnResult()
                        .getResponseBody());
    }

    private void vehiculo(
            String placa,
            String tipo,
            String estado,
            boolean exento,
            @org.jspecify.annotations.Nullable LocalDate hasta) {
        db.sql(
                        "INSERT INTO vehicle (plate, type, status, pico_placa_exento,"
                                + " pico_placa_motivo, pico_placa_exento_hasta) VALUES ('"
                                + placa
                                + "', '"
                                + tipo
                                + "', '"
                                + estado
                                + "', "
                                + exento
                                + ", "
                                + (exento ? "'Salvoconducto'" : "NULL")
                                + ", "
                                + (hasta == null ? "NULL" : "'" + hasta + "'")
                                + ")")
                .then()
                .block();
    }
}
