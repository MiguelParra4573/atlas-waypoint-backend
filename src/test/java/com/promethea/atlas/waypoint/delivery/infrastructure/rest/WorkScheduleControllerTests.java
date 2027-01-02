package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/** El 401 y el 403 de estas rutas los cubre {@code AuthorizationMatrixTests}. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class WorkScheduleControllerTests {

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient base;

    @BeforeEach
    void limpiarBase() {
        limpiador.limpiar();
    }

    @Test
    void sinNadaGuardadoDevuelveElGeneralConLosValoresIniciales() {
        List<WorkScheduleResponse> horarios = listar();

        assertThat(horarios).hasSize(1);
        WorkScheduleResponse general = horarios.get(0);
        assertThat(general.centerId()).isNull();
        assertThat(general.days()).hasSize(5);
        assertThat(general.days().get(0))
                .isEqualTo(new WorkScheduleResponse.Dia(1, "08:00", "18:00"));
        assertThat(general.breakMinutes()).isNull();
        assertThat(general.noticeMinutes()).isEqualTo(120);
        assertThat(general.serviceMinutes()).isEqualTo(5);
    }

    @Test
    void elCentroTieneSuExcepcionYVuelveAlGeneral() {
        UUID centro = crearCentro("Quito norte");
        guardar("/work-schedules/default", cuerpo("09:00", null)).expectStatus().isOk();
        guardar("/work-schedules/centers/" + centro, cuerpo("07:00", 30))
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.centerId")
                .isEqualTo(centro.toString())
                .jsonPath("$.breakMinutes")
                .isEqualTo(30);

        assertThat(listar())
                .extracting(horario -> horario.days().get(0).start())
                .containsExactly("09:00", "07:00");

        client.delete()
                .uri("/work-schedules/centers/{id}", centro)
                .exchange()
                .expectStatus()
                .isNoContent();

        assertThat(listar()).extracting(WorkScheduleResponse::centerId).containsOnlyNulls();
    }

    @Test
    void unCentroInexistenteDevuelve404() {
        guardar("/work-schedules/centers/" + UUID.randomUUID(), cuerpo("08:00", null))
                .expectStatus()
                .isNotFound();
        client.delete()
                .uri("/work-schedules/centers/{id}", UUID.randomUUID())
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    void elFormatoInvalidoDevuelve422PorCampo() {
        var dia = Map.of("dayOfWeek", 8, "start", "8:00", "end", "18:00");

        guardar("/work-schedules/default", Map.of("days", List.of(dia), "loadMinutes", 60))
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[*].field")
                .value(
                        campos ->
                                assertThat((List<?>) campos)
                                        .map(String::valueOf)
                                        .containsExactlyInAnyOrder(
                                                "days[0].dayOfWeek",
                                                "days[0].start",
                                                "closingMarginMinutes",
                                                "noticeMinutes",
                                                "serviceMinutes"));
    }

    @Test
    void lasReglasDelHorarioDevuelven422PorCampo() {
        guardar("/work-schedules/default", cuerpo("19:00", null))
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("days[0].end");
    }

    @Test
    void dosGuardadosSimultaneosNoDuplicanFilas() {
        UUID centro = crearCentro("Quito norte");

        for (String ruta :
                List.of("/work-schedules/default", "/work-schedules/centers/" + centro)) {
            List<Integer> estados =
                    Flux.range(0, 8)
                            .flatMap(
                                    i ->
                                            Mono.fromCallable(
                                                            () ->
                                                                    guardar(
                                                                                    ruta,
                                                                                    cuerpo(
                                                                                            "08:00",
                                                                                            null))
                                                                            .returnResult(
                                                                                    Void.class)
                                                                            .getStatus()
                                                                            .value())
                                                    .subscribeOn(Schedulers.boundedElastic()),
                                    8)
                            .collectList()
                            .block();
            assertThat(estados).hasSize(8).containsOnly(200);
        }

        assertThat(contar("work_schedule")).isEqualTo(2);
        assertThat(contar("work_schedule_day")).isEqualTo(2);
    }

    private long contar(String tabla) {
        return Objects.requireNonNull(
                base.sql("SELECT count(*) FROM " + tabla)
                        .map(fila -> Objects.requireNonNull(fila.get(0, Long.class)))
                        .one()
                        .block());
    }

    private static Map<String, Object> cuerpo(String entrada, Integer pausa) {
        var cuerpo = new HashMap<String, Object>();
        cuerpo.put("days", List.of(Map.of("dayOfWeek", 1, "start", entrada, "end", "18:00")));
        cuerpo.put("loadMinutes", 60);
        cuerpo.put("closingMarginMinutes", 60);
        cuerpo.put("breakMinutes", pausa);
        cuerpo.put("noticeMinutes", 120);
        cuerpo.put("serviceMinutes", 5);
        return cuerpo;
    }

    private WebTestClient.ResponseSpec guardar(String ruta, Map<String, ?> cuerpo) {
        return client.put().uri(ruta).bodyValue(cuerpo).exchange();
    }

    private List<WorkScheduleResponse> listar() {
        return Objects.requireNonNull(
                client.get()
                        .uri("/work-schedules")
                        .exchange()
                        .expectStatus()
                        .isOk()
                        .expectBodyList(WorkScheduleResponse.class)
                        .returnResult()
                        .getResponseBody());
    }

    private UUID crearCentro(String nombre) {
        return Objects.requireNonNull(
                        client.post()
                                .uri("/distribution-centers")
                                .bodyValue(Map.of("name", nombre, "lat", -0.18, "lon", -78.47))
                                .exchange()
                                .expectStatus()
                                .isCreated()
                                .expectBody(DistributionCenterResponse.class)
                                .returnResult()
                                .getResponseBody())
                .id();
    }
}
