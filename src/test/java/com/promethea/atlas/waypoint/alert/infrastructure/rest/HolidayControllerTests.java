package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import static com.promethea.atlas.waypoint.security.domain.Permission.GESTIONAR_ALERTAS;
import static com.promethea.atlas.waypoint.security.domain.Permission.VER_OPERACION;
import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.alert.application.CalendarioDeFeriados;
import io.r2dbc.spi.Connection;
import io.r2dbc.spi.ConnectionFactory;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

/** P22 por HTTP, con Postgres. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class HolidayControllerTests {

    @Autowired WebTestClient client;
    @Autowired TokensDePrueba tokens;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired ConnectionFactory conexiones;
    @Autowired CalendarioDeFeriados calendario;

    UUID admin;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        admin =
                Objects.requireNonNull(
                        db.sql(
                                        "INSERT INTO app_user (email, full_name, password_hash,"
                                                + " role) VALUES ('admin@flota.test', 'Admin', 'x',"
                                                + " 'ADMIN') RETURNING id")
                                .map(fila -> fila.get("id", UUID.class))
                                .one()
                                .block());
    }

    @AfterEach
    void limpiar() {
        limpiador.limpiar();
    }

    private String token() {
        return tokens.deUsuario(admin, EnumSet.of(GESTIONAR_ALERTAS));
    }

    private static Map<String, String> cuerpo(String date, String name, String kind) {
        return Map.of("date", date, "name", name, "kind", kind);
    }

    private WebTestClient.ResponseSpec alta(Map<String, String> cuerpo) {
        return client.post()
                .uri("/holidays")
                .headers(c -> c.setBearerAuth(token()))
                .bodyValue(cuerpo)
                .exchange();
    }

    private UUID crear(String date) {
        Map<?, ?> creado =
                alta(cuerpo(date, "Prueba", "SUSPENSION"))
                        .expectStatus()
                        .isCreated()
                        .expectBody(Map.class)
                        .returnResult()
                        .getResponseBody();
        return UUID.fromString(Objects.requireNonNull(creado).get("id").toString());
    }

    private WebTestClient.ResponseSpec listar(String consulta) {
        return client.get()
                .uri("/holidays" + consulta)
                .headers(c -> c.setBearerAuth(token()))
                .exchange();
    }

    @Test
    void listaLosSembradosDe2027PorFecha() {
        listar("?year=2027")
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(11)
                .jsonPath("$[0].date")
                .isEqualTo("2027-01-01")
                .jsonPath("$[0].name")
                .isEqualTo("Año Nuevo")
                .jsonPath("$[0].kind")
                .isEqualTo("FERIADO")
                .jsonPath("$[10].date")
                .isEqualTo("2027-12-25");
    }

    @Test
    void sinAnioRespondeYUnAnioSinDatosVieneVacio() {
        listar("").expectStatus().isOk();
        listar("?year=2030").expectStatus().isOk().expectBody().json("[]");
    }

    @Test
    void anioInvalidoDa422() {
        for (String anio : new String[] {"1999", "2101", "abc"}) {
            listar("?year=" + anio)
                    .expectStatus()
                    .isEqualTo(422)
                    .expectBody()
                    .jsonPath("$.field")
                    .isEqualTo("year");
        }
    }

    @Test
    void altaDa201ConLocationYSeConsultaPorFecha() {
        alta(cuerpo("2028-02-29", "  Bisiesto  ", "SUSPENSION"))
                .expectStatus()
                .isCreated()
                .expectHeader()
                .valueMatches("Location", "/holidays/.+")
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo("Bisiesto")
                .jsonPath("$.date")
                .isEqualTo("2028-02-29")
                .jsonPath("$.kind")
                .isEqualTo("SUSPENSION");

        assertThat(calendario.delDia(LocalDate.of(2028, 2, 29)).block(Duration.ofSeconds(5)))
                .isNotNull();
        assertThat(calendario.delDia(LocalDate.of(2028, 3, 1)).block(Duration.ofSeconds(5)))
                .isNull();
    }

    @Test
    void fechaRepetidaDa409() {
        alta(cuerpo("2027-12-25", "Otra", "FERIADO")).expectStatus().isEqualTo(409);

        UUID id = crear("2027-12-26");
        client.put()
                .uri("/holidays/" + id)
                .headers(c -> c.setBearerAuth(token()))
                .bodyValue(cuerpo("2027-12-25", "Otra", "FERIADO"))
                .exchange()
                .expectStatus()
                .isEqualTo(409);
    }

    @Test
    void datosInvalidosDan422() {
        alta(cuerpo("2027-02-29", "X", "FERIADO"))
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("date");
        alta(cuerpo("2027-03-01", "X", "OTRA"))
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("kind");
        alta(cuerpo("2027-03-01", "   ", "FERIADO"))
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("name");
    }

    @Test
    void editaConservandoElAutorDelAltaYBorra() {
        UUID id = crear("2027-06-01");

        client.put()
                .uri("/holidays/" + id)
                .headers(c -> c.setBearerAuth(token()))
                .bodyValue(cuerpo("2027-06-01", "Cambiado", "FERIADO"))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo("Cambiado");
        assertThat(
                        db.sql(
                                        "SELECT count(*) AS n FROM holiday WHERE id = :id AND"
                                                + " created_by = :admin AND updated_by = :admin")
                                .bind("id", id)
                                .bind("admin", admin)
                                .map(fila -> fila.get("n", Long.class))
                                .one()
                                .block())
                .isEqualTo(1);

        client.delete()
                .uri("/holidays/" + id)
                .headers(c -> c.setBearerAuth(token()))
                .exchange()
                .expectStatus()
                .isNoContent();
        esperarAuditadas(3);
        assertThat(
                        db.sql(
                                        "SELECT string_agg(action, ',' ORDER BY action) AS a FROM"
                                                + " audit_log WHERE entity_type = 'holidays'")
                                .map(fila -> fila.get("a", String.class))
                                .one()
                                .block())
                .isEqualTo("BAJA,CREAR,EDITAR");
    }

    /** La auditoría se escribe después de responder. */
    private void esperarAuditadas(long total) {
        long limite = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (auditadas() != total && System.nanoTime() < limite) {
            Thread.onSpinWait();
        }
        assertThat(auditadas()).isEqualTo(total);
    }

    private long auditadas() {
        return Objects.requireNonNull(
                db.sql("SELECT count(*) AS n FROM audit_log WHERE entity_type = 'holidays'")
                        .map(fila -> fila.get("n", Long.class))
                        .one()
                        .block());
    }

    @Test
    void inexistenteDa404() {
        String uri = "/holidays/" + UUID.randomUUID();
        client.put()
                .uri(uri)
                .headers(c -> c.setBearerAuth(token()))
                .bodyValue(cuerpo("2027-06-02", "X", "FERIADO"))
                .exchange()
                .expectStatus()
                .isNotFound();
        client.delete()
                .uri(uri)
                .headers(c -> c.setBearerAuth(token()))
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    private static Map<String, Object> carga(String onExisting, List<Map<String, String>> dias) {
        return Map.of("holidays", dias, "onExisting", onExisting);
    }

    private WebTestClient.ResponseSpec cargar(Object cuerpo) {
        return client.post()
                .uri("/holidays/bulk")
                .headers(c -> c.setBearerAuth(token()))
                .bodyValue(cuerpo)
                .exchange();
    }

    private static List<Map<String, String>> diasDesde(LocalDate primero, int cuantos) {
        return IntStream.range(0, cuantos)
                .mapToObj(i -> cuerpo(primero.plusDays(i).toString(), "Día " + i, "FERIADO"))
                .toList();
    }

    private void esperarResumen(
            WebTestClient.ResponseSpec respuesta, int creados, int cambiados, int omitidos) {
        respuesta
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.created")
                .isEqualTo(creados)
                .jsonPath("$.updated")
                .isEqualTo(cambiados)
                .jsonPath("$.skipped")
                .isEqualTo(omitidos);
    }

    private String texto(String sql) {
        return Objects.requireNonNull(
                db.sql(sql).map(fila -> fila.get(0, String.class)).one().block());
    }

    private String filasDe(int anio) {
        return texto("SELECT count(*)::text FROM holiday WHERE extract(year FROM date) = " + anio);
    }

    private String navidad() {
        return texto(
                "SELECT concat_ws('|', id, name, kind) FROM holiday WHERE date = '2027-12-25'");
    }

    @Test
    void cargaCreaYConSkipNoTocaLoQueYaEsta() {
        String antes = navidad();

        esperarResumen(
                cargar(
                        carga(
                                "SKIP",
                                List.of(
                                        cuerpo("2027-12-25", "Otra", "SUSPENSION"),
                                        cuerpo("2029-01-01", "  Año Nuevo  ", "FERIADO")))),
                1,
                0,
                1);

        assertThat(navidad()).isEqualTo(antes);
        assertThat(
                        texto(
                                "SELECT name FROM holiday WHERE date = '2029-01-01' AND created_by"
                                        + " = '"
                                        + admin
                                        + "'"))
                .isEqualTo("Año Nuevo");
    }

    @Test
    void cargaConUpdateCambiaConservandoElIdYCuentaLoIdenticoComoOmitido() {
        String id = texto("SELECT id::text FROM holiday WHERE date = '2027-12-25'");
        var envio =
                carga(
                        "UPDATE",
                        List.of(
                                cuerpo("2027-12-25", "Puente", "SUSPENSION"),
                                cuerpo("2027-01-01", "Año Nuevo", "FERIADO")));

        esperarResumen(cargar(envio), 0, 1, 1);
        assertThat(navidad()).isEqualTo(id + "|Puente|SUSPENSION");
        esperarResumen(cargar(envio), 0, 0, 2);
    }

    @Test
    void cargaConVariasFilasInvalidasLasDevuelveTodasYNoGuardaNinguna() {
        Map<String, Object> envio = new HashMap<>();
        envio.put(
                "holidays",
                Arrays.asList(
                        cuerpo("2029-05-01", "Bien", "FERIADO"),
                        cuerpo("2029-02-29", "", "OTRA"),
                        null,
                        cuerpo("2029-05-01", "Repetida", "FERIADO")));

        cargar(envio)
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.errors[*].field")
                .value(
                        campos ->
                                assertThat(campos)
                                        .isEqualTo(
                                                List.of(
                                                        "onExisting",
                                                        "holidays[1].date",
                                                        "holidays[1].name",
                                                        "holidays[1].kind",
                                                        "holidays[2].date",
                                                        "holidays[2].name",
                                                        "holidays[2].kind",
                                                        "holidays[3].date")))
                .jsonPath("$.errors[0].message")
                .isNotEmpty();
        assertThat(filasDe(2029)).isEqualTo("0");
    }

    @Test
    void cargaAdmite366DiasPeroNo367() {
        LocalDate primero = LocalDate.of(2028, 1, 1);

        cargar(carga("SKIP", diasDesde(primero, 367)))
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("holidays");
        assertThat(filasDe(2028)).isEqualTo("0");

        esperarResumen(cargar(carga("SKIP", diasDesde(primero, 366))), 366, 0, 0);
        assertThat(filasDe(2028)).isEqualTo("366");

        cargar(carga("SKIP", List.of()))
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("holidays");
    }

    /** Otra conexión ocupa la segunda fecha y confirma cuando la carga ya la está insertando. */
    @Test
    void unaInsercionSimultaneaDa409YNoQuedaNadaDeLaCarga() {
        Connection otra = Objects.requireNonNull(Mono.from(conexiones.create()).block());
        try {
            Mono.from(otra.beginTransaction()).block();
            Mono.from(
                            otra.createStatement(
                                            "INSERT INTO holiday (date, name, kind) VALUES"
                                                    + " ('2029-06-02', 'Antes', 'FERIADO')")
                                    .execute())
                    .flatMap(r -> Mono.from(r.getRowsUpdated()))
                    .block();
            var respuesta =
                    CompletableFuture.supplyAsync(
                            () ->
                                    cargar(carga("SKIP", diasDesde(LocalDate.of(2029, 6, 1), 2)))
                                            .returnResult(Void.class)
                                            .getStatus()
                                            .value());
            esperarBloqueo();
            Mono.from(otra.commitTransaction()).block();

            assertThat(respuesta.join()).isEqualTo(409);
        } finally {
            Mono.from(otra.close()).block();
        }
        assertThat(texto("SELECT string_agg(name, ',') FROM holiday WHERE date >= '2029-06-01'"))
                .isEqualTo("Antes");
    }

    private void esperarBloqueo() {
        long limite = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        String sql = "SELECT count(*)::text FROM pg_locks WHERE NOT granted";
        while ("0".equals(texto(sql)) && System.nanoTime() < limite) {
            Thread.onSpinWait();
        }
        assertThat(texto(sql)).isNotEqualTo("0");
    }

    @Test
    void cargaQuedaAuditadaComoCargaMasiva() {
        esperarResumen(cargar(carga("SKIP", diasDesde(LocalDate.of(2029, 1, 1), 2))), 2, 0, 0);

        esperarAuditadas(1);
        assertThat(texto("SELECT action FROM audit_log WHERE entity_type = 'holidays'"))
                .isEqualTo("CARGA_MASIVA");
    }

    @Test
    void sinPermisoDa403() {
        client.get()
                .uri("/holidays")
                .headers(c -> c.setBearerAuth(tokens.con(EnumSet.of(VER_OPERACION))))
                .exchange()
                .expectStatus()
                .isForbidden();
    }
}
