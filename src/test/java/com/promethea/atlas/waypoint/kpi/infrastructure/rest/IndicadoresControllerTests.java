package com.promethea.atlas.waypoint.kpi.infrastructure.rest;

import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.kpi.domain.Indicador;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

/** {@code /kpi-settings} por HTTP, con Postgres real. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class IndicadoresControllerTests {

    @Autowired WebTestClient client;

    private static String ajuste(Indicador codigo, boolean visible, @Nullable Double meta) {
        return String.format(
                "{\"code\":\"%s\",\"visible\":%s,\"target\":%s}", codigo, visible, meta);
    }

    private static List<String> todos() {
        return new ArrayList<>(
                Arrays.stream(Indicador.values()).map(i -> ajuste(i, true, null)).toList());
    }

    private WebTestClient.ResponseSpec guardar(List<String> ajustes) {
        return client.put()
                .uri("/kpi-settings")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"indicators\":[" + String.join(",", ajustes) + "]}")
                .exchange();
    }

    @Test
    void guardaElOrdenLaVisibilidadYLaMeta() {
        List<String> ajustes = todos().reversed();
        ajustes = new ArrayList<>(ajustes);
        ajustes.remove(ajuste(Indicador.UTILIZACION, true, null));
        ajustes.addFirst(ajuste(Indicador.UTILIZACION, false, 72.5));

        guardar(ajustes).expectStatus().isOk();

        client.get()
                .uri("/kpi-settings")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.indicators.length()")
                .isEqualTo(Indicador.values().length)
                .jsonPath("$.indicators[0].code")
                .isEqualTo("UTILIZACION")
                .jsonPath("$.indicators[0].visible")
                .isEqualTo(false)
                .jsonPath("$.indicators[0].target")
                .isEqualTo(72.5)
                .jsonPath("$.indicators[1].code")
                .isEqualTo("TIEMPO_DE_RECONOCIMIENTO")
                .jsonPath("$.indicators[1].target")
                .doesNotExist();
    }

    @Test
    void unaListaIncompletaDa422YNoCambiaNada() {
        guardar(todos()).expectStatus().isOk();

        guardar(todos().subList(0, 3))
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("indicators");

        client.get()
                .uri("/kpi-settings")
                .exchange()
                .expectBody()
                .jsonPath("$.indicators[0].code")
                .isEqualTo("VEHICULOS_CON_SENAL");
    }

    @Test
    void unaMetaFueraDeRangoDa422() {
        List<String> ajustes = todos();
        ajustes.set(0, ajuste(Indicador.VEHICULOS_CON_SENAL, true, 101.0));

        guardar(ajustes).expectStatus().isEqualTo(422);
    }

    @Test
    void unCodigoFueraDelCatalogoDa422() {
        List<String> ajustes = todos();
        ajustes.set(0, "{\"code\":\"INVENTADO\",\"visible\":true}");

        guardar(ajustes)
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("indicators");
    }
}
