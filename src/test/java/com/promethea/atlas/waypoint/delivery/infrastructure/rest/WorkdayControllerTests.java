package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.delivery.application.MotorDeRutas;
import com.promethea.atlas.waypoint.delivery.application.MotorDeRutasException;
import com.promethea.atlas.waypoint.delivery.domain.Coordenada;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryWindowTemplate;
import com.promethea.atlas.waypoint.delivery.domain.FalloDeRuta.Motivo;
import com.promethea.atlas.waypoint.delivery.domain.Tramo;
import com.promethea.atlas.waypoint.security.domain.Permission;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Guardar y consultar jornadas contra Postgres real, con un motor de rutas falso. */
@Import({TestcontainersConfiguration.class, WorkdayControllerTests.ConMotorFalso.class})
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient(timeout = "PT60S")
class WorkdayControllerTests {

    /** Las paradas están en línea: el orden corto es de la más cercana a la más lejana. */
    static class MotorFalso implements MotorDeRutas {
        volatile boolean caido;
        volatile Mono<Void> antesDeTrazar = Mono.empty();
        final AtomicInteger llamadas = new AtomicInteger();

        @Override
        public Mono<double[][]> tiempos(List<Coordenada> puntos) {
            return responder(
                    puntos.stream()
                            .map(
                                    a ->
                                            puntos.stream()
                                                    .mapToDouble(
                                                            b ->
                                                                    1e5
                                                                            * Math.abs(
                                                                                    a.latitud()
                                                                                            - b
                                                                                                    .latitud()))
                                                    .toArray())
                            .toArray(double[][]::new));
        }

        @Override
        public Mono<List<Tramo>> trazar(List<Coordenada> recorrido) {
            return antesDeTrazar.then(
                    responder(
                            IntStream.range(1, recorrido.size())
                                    .mapToObj(i -> new Tramo("calles" + i, 1000, 600))
                                    .toList()));
        }

        private <T> Mono<T> responder(T respuesta) {
            return Mono.defer(
                    () -> {
                        llamadas.incrementAndGet();
                        return caido
                                ? Mono.error(new MotorDeRutasException(Motivo.MOTOR_NO_DISPONIBLE))
                                : Mono.just(respuesta);
                    });
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ConMotorFalso {
        @Bean
        @Primary
        MotorFalso motorFalso() {
            return new MotorFalso();
        }
    }

    @Autowired WebTestClient client;
    @Autowired TokensDePrueba tokens;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired MotorFalso motor;

    private UUID centro;
    private List<LocalDate> dias;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        motor.caido = false;
        motor.antesDeTrazar = Mono.empty();
        motor.llamadas.set(0);
        centro = centro("Norte");
        vehiculo("PBA-1234");
        vehiculo("PBB-1234");
        LocalDate hoy = LocalDate.now(DeliveryWindowTemplate.ZONA);
        // Con el horario inicial, de lunes a viernes: en una semana siempre hay cinco.
        dias =
                hoy.datesUntil(hoy.plusDays(8))
                        .filter(dia -> dia.getDayOfWeek().getValue() <= 5)
                        .limit(5)
                        .toList();
    }

    private UUID centro(String nombre) {
        return uno(
                "INSERT INTO distribution_center (name, lat, lon) VALUES ('"
                        + nombre
                        + "', -0.1, -78.48) RETURNING id");
    }

    private UUID vehiculo(String placa) {
        return uno(
                "INSERT INTO vehicle (plate, type, capacity_kg, status) VALUES ('"
                        + placa
                        + "', 'TRUCK', 1000, 'IDLE') RETURNING id");
    }

    private UUID uno(String sql) {
        return db.sql(sql).mapValue(UUID.class).one().block(Duration.ofSeconds(10));
    }

    private void ejecutar(String sql) {
        db.sql(sql).then().block(Duration.ofSeconds(10));
    }

    private long contar(String tabla) {
        return db.sql("SELECT count(*) FROM " + tabla).mapValue(Long.class).one().block();
    }

    private Map<String, Object> fila(String codigo, double lat) {
        return fila(codigo, "PBA-1234", dias.get(0), lat);
    }

    private static Map<String, Object> fila(
            String codigo, String placa, LocalDate dia, double lat) {
        var fila = new HashMap<String, Object>();
        fila.put("date", dia.toString());
        fila.put("plate", placa);
        fila.put("code", codigo);
        fila.put("recipient", "Ana Pérez");
        fila.put("address", "Calle " + lat);
        fila.put("cargoKg", 10);
        fila.put("lat", lat);
        fila.put("lon", -78.48);
        return fila;
    }

    private WebTestClient.ResponseSpec enviar(Object... filas) {
        return enviarDesde(centro, List.of(filas));
    }

    private WebTestClient.ResponseSpec enviarDesde(UUID desde, List<?> filas) {
        // La respuesta de 500 paquetes tampoco cabe en los 256 KB del cliente de pruebas.
        return client.mutate()
                .codecs(codecs -> codecs.defaultCodecs().maxInMemorySize(4 * 1024 * 1024))
                .build()
                .post()
                .uri("/workdays/bulk")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("centerId", desde, "rows", filas))
                .exchange();
    }

    private List<WorkdayResponse> guardar(Object... filas) {
        return enviar(filas)
                .expectStatus()
                .isCreated()
                .expectBody(WorkdayBulkResponse.class)
                .returnResult()
                .getResponseBody()
                .workdays();
    }

    private WorkdayResponse leer(UUID id) {
        return client.get()
                .uri("/workdays/{id}", id)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(WorkdayResponse.class)
                .returnResult()
                .getResponseBody();
    }

    private WebTestClient.ResponseSpec reintentar(UUID id, int version) {
        return client.post()
                .uri("/workdays/{id}/route", id)
                .bodyValue(Map.of("version", version))
                .exchange();
    }

    private static List<String> codigos(WorkdayResponse jornada) {
        return jornada.stops().stream()
                .flatMap(parada -> parada.packages().stream())
                .map(WorkdayResponse.Parcel::code)
                .toList();
    }

    /** Criterio 1 de P23. */
    @Test
    void diezFilasDeDosPlacasSonDosJornadasConSusPaquetes() {
        List<WorkdayResponse> jornadas =
                guardar(
                        IntStream.range(0, 10)
                                .mapToObj(
                                        i ->
                                                fila(
                                                        "P" + i,
                                                        i % 2 == 0 ? "PBA-1234" : "PBB-1234",
                                                        dias.get(0),
                                                        -0.2 - i / 100.0))
                                .toArray());

        assertThat(jornadas)
                .extracting(jornada -> jornada.vehicle().plate())
                .containsExactly("PBA-1234", "PBB-1234");
        assertThat(codigos(jornadas.get(0))).containsExactly("P0", "P2", "P4", "P6", "P8");
        assertThat(codigos(jornadas.get(1))).containsExactly("P1", "P3", "P5", "P7", "P9");
        assertThat(jornadas).allMatch(jornada -> jornada.status().equals("DRAFT"));
        assertThat(contar("delivery WHERE vehicle_id IS NOT NULL")).isZero();
    }

    /** Criterio 2 de P23. */
    @Test
    void laMismaListaOtraVezNoCreaNada() {
        Object[] filas = {fila("A", -0.2), fila("B", -0.3)};
        guardar(filas);

        enviar(filas)
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[*].field")
                .isEqualTo(List.of("rows[0].code", "rows[1].code"))
                .jsonPath("$.errors[0].message")
                .isEqualTo("Ya hay un paquete con este código.");

        assertThat(contar("delivery")).isEqualTo(2);
        assertThat(contar("workday")).isEqualTo(1);
    }

    /** Criterios 3 y 7 de P23, y el objeto completo. */
    @Test
    void laJornadaSaleOrdenadaTrazadaYConSusHoras() {
        uno(
                "WITH d AS (INSERT INTO driver (full_name) VALUES ('Luis Mora') RETURNING id)"
                        + " INSERT INTO driver_assignment (driver_id, vehicle_id, started_at)"
                        + " SELECT d.id, v.id, now() FROM d, vehicle v WHERE v.plate = 'PBA-1234'"
                        + " RETURNING id");

        UUID id =
                guardar(
                                fila("LEJOS", -0.4),
                                fila("CERCA", -0.2),
                                fila("LEJOS-2", -0.4),
                                fila("LEJOS-3", -0.4),
                                fila("MEDIO", -0.3))
                        .get(0)
                        .id();

        WorkdayResponse jornada = leer(id);
        assertThat(jornada.version()).isZero();
        assertThat(jornada.date()).isEqualTo(dias.get(0));
        assertThat(jornada.driverName()).isEqualTo("Luis Mora");
        assertThat(jornada.center().name()).isEqualTo("Norte");
        assertThat(jornada.center().lat()).isEqualByComparingTo("-0.1");
        assertThat(jornada.totalKg()).isEqualTo(50);
        assertThat(jornada.issues()).isEmpty();
        assertThat(jornada.stops())
                .extracting(WorkdayResponse.Stop::letter)
                .containsExactly("A", "B", "C");
        assertThat(codigos(jornada))
                .containsExactly("CERCA", "MEDIO", "LEJOS", "LEJOS-2", "LEJOS-3");
        assertThat(jornada.stops())
                .extracting(WorkdayResponse.Stop::legPolyline)
                .containsExactly("calles1", "calles2", "calles3");
        assertThat(jornada.stops().get(0).radiusM()).isEqualTo(100);
        assertThat(jornada.stops().get(0).visitOrder()).isNull();
        assertThat(jornada.loadOrder())
                .containsExactly(
                        jornada.stops().get(2).id(),
                        jornada.stops().get(1).id(),
                        jornada.stops().get(0).id());

        var salida = dias.get(0).atTime(9, 0).atZone(DeliveryWindowTemplate.ZONA).toInstant();
        assertThat(jornada.departureAt().toInstant()).isEqualTo(salida);
        assertThat(jornada.returnLimitAt().toInstant()).isEqualTo(salida.plusSeconds(8 * 3600));
        assertThat(jornada.stops())
                .extracting(parada -> parada.plannedArrivalAt().toInstant())
                .containsExactly(
                        salida.plusSeconds(600),
                        salida.plusSeconds(1500),
                        salida.plusSeconds(2400));
        assertThat(jornada.route().status()).isEqualTo("READY");
        assertThat(jornada.route().returnPolyline()).isEqualTo("calles4");
        assertThat(jornada.route().distanceM()).isEqualTo(4000);
        assertThat(jornada.route().durationS()).isEqualTo(3300);
        assertThat(jornada.route().plannedReturnAt().toInstant())
                .isEqualTo(salida.plusSeconds(3300));
        assertThat(jornada.route().overtimeMinutes()).isZero();

        String crudo =
                client.get()
                        .uri("/workdays/{id}", id)
                        .exchange()
                        .expectBody(String.class)
                        .returnResult()
                        .getResponseBody();
        assertThat(crudo).containsPattern("\"departureAt\":\"[^\"]+(Z|[+-]\\d\\d:\\d\\d)\"");
    }

    /** Criterio 8 de P23. */
    @Test
    void conElMotorCaidoSeGuardaEnElOrdenDeLaListaYAlReintentarSeTraza() {
        motor.caido = true;

        WorkdayResponse guardada = guardar(fila("LEJOS", -0.4), fila("CERCA", -0.2)).get(0);

        assertThat(codigos(guardada)).containsExactly("LEJOS", "CERCA");
        assertThat(guardada.route().status()).isEqualTo("MISSING");
        assertThat(guardada.stops()).allMatch(parada -> parada.plannedArrivalAt() == null);
        assertThat(guardada.issues()).containsExactly("ROUTE_MISSING");

        reintentar(guardada.id(), 0)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.route.status")
                .isEqualTo("MISSING")
                .jsonPath("$.version")
                .isEqualTo(0);

        motor.caido = false;
        reintentar(guardada.id(), 0)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.route.status")
                .isEqualTo("READY")
                .jsonPath("$.version")
                .isEqualTo(1)
                .jsonPath("$.issues")
                .isEmpty();
        assertThat(codigos(leer(guardada.id()))).containsExactly("LEJOS", "CERCA");
        // Ya trazada no vuelve a consultar ni sube la versión.
        int antes = motor.llamadas.get();
        reintentar(guardada.id(), 1)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.version")
                .isEqualTo(1);
        assertThat(motor.llamadas.get()).isEqualTo(antes);
        esperarAuditoria(
                "action = 'TRAZAR_RUTA' AND entity_type = 'workdays' AND entity_id = '"
                        + guardada.id()
                        + "'",
                3);
    }

    @Test
    void conElMotorCaidoYMuchasJornadasNoInsisteConTodas() {
        motor.caido = true;
        List<Object> filas = new ArrayList<>();
        for (LocalDate dia : dias) {
            for (String placa : List.of("PBA-1234", "PBB-1234")) {
                filas.add(fila(placa + dia + "1", placa, dia, -0.2));
                filas.add(fila(placa + dia + "2", placa, dia, -0.3));
            }
        }

        List<WorkdayResponse> jornadas = guardar(filas.toArray());

        assertThat(jornadas).hasSize(10).allMatch(j -> j.route().status().equals("MISSING"));
        assertThat(motor.llamadas.get()).isLessThanOrEqualTo(4);
    }

    @Test
    void elReintentoNoPisaUnCambioMasNuevo() {
        motor.caido = true;
        UUID id = guardar(fila("A", -0.2), fila("B", -0.3)).get(0).id();
        motor.caido = false;

        reintentar(id, 7).expectStatus().isEqualTo(HttpStatus.CONFLICT);
        motor.antesDeTrazar =
                db.sql("UPDATE workday SET version = version + 1").fetch().rowsUpdated().then();
        reintentar(id, 0).expectStatus().isEqualTo(HttpStatus.CONFLICT);

        WorkdayResponse jornada = leer(id);
        assertThat(jornada.version()).isEqualTo(1);
        assertThat(jornada.route().status()).isEqualTo("MISSING");
    }

    @Test
    void soloSeReintentaUnBorradorQueExiste() {
        motor.caido = true;
        UUID id = guardar(fila("A", -0.2)).get(0).id();
        ejecutar("UPDATE workday SET status = 'CANCELLED'");

        reintentar(id, 0).expectStatus().isEqualTo(HttpStatus.CONFLICT);
        reintentar(UUID.randomUUID(), 0).expectStatus().isNotFound();
        client.post()
                .uri("/workdays/{id}/route", id)
                .bodyValue(Map.of())
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        client.get()
                .uri("/workdays/{id}", UUID.randomUUID())
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    /** Criterio 9 de P23. */
    @Test
    void unaListaDeVariosDiasCreaUnaJornadaPorDiaYLaFilaAOchoDiasLaRechaza() {
        List<Object> filas =
                new ArrayList<>(
                        dias.stream()
                                .map(dia -> (Object) fila("P" + dia, "PBA-1234", dia, -0.2))
                                .toList());
        LocalDate lejos = LocalDate.now(DeliveryWindowTemplate.ZONA).plusDays(8);

        List<Object> conUnaLejana = new ArrayList<>(filas);
        conUnaLejana.add(fila("LEJANA", "PBA-1234", lejos, -0.2));
        enviarDesde(centro, conUnaLejana)
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[*].field")
                .isEqualTo(List.of("rows[5].date"));
        assertThat(contar("workday")).isZero();

        assertThat(guardar(filas.toArray()))
                .extracting(WorkdayResponse::date)
                .containsExactlyElementsOf(dias);
    }

    @Test
    void unaFilaSinUbicarImpideGuardar() {
        var perdida = fila("B", -0.2);
        perdida.remove("lat");
        perdida.remove("lon");

        enviar(fila("A", -0.2), perdida)
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("rows[1].address")
                .jsonPath("$.errors[0].message")
                .isEqualTo("Ubica la dirección en el mapa antes de guardar.");

        assertThat(contar("workday")).isZero();
        assertThat(contar("location")).isZero();
    }

    /** Criterio 10 de P23: cambiar el horario no altera las jornadas ya hechas. */
    @Test
    void elHorarioNuevoSoloRigeEnLasJornadasNuevas() {
        UUID vieja = guardar(fila("A", -0.2)).get(0).id();
        var laborables =
                IntStream.rangeClosed(1, 5)
                        .mapToObj(dia -> Map.of("dayOfWeek", dia, "start", "08:00", "end", "17:30"))
                        .toList();
        client.put()
                .uri("/work-schedules/default")
                .bodyValue(
                        Map.of(
                                "days", laborables,
                                "loadMinutes", 60,
                                "closingMarginMinutes", 60,
                                "noticeMinutes", 120,
                                "serviceMinutes", 15))
                .exchange()
                .expectStatus()
                .is2xxSuccessful();

        WorkdayResponse nueva = guardar(fila("B", "PBB-1234", dias.get(0), -0.2)).get(0);
        WorkdayResponse ampliada = guardar(fila("C", -0.3)).get(0);

        var cuatroYMedia =
                dias.get(0).atTime(16, 30).atZone(DeliveryWindowTemplate.ZONA).toInstant();
        assertThat(nueva.returnLimitAt().toInstant()).isEqualTo(cuatroYMedia);
        assertThat(ampliada.id()).isEqualTo(vieja);
        assertThat(ampliada.returnLimitAt().toInstant()).isEqualTo(cuatroYMedia.plusSeconds(1800));
        assertThat(ampliada.route().durationS()).isEqualTo(3 * 600 + 2 * 300);
    }

    @Test
    void aUnBorradorDelMismoCentroSeLeSumanLosPaquetes() {
        WorkdayResponse antes = guardar(fila("A", -0.3), fila("B", -0.4)).get(0);

        WorkdayResponse misma = guardar(fila("C", -0.3)).get(0);
        assertThat(misma.id()).isEqualTo(antes.id());
        assertThat(misma.version()).isEqualTo(1);
        assertThat(codigos(misma)).containsExactly("A", "C", "B");
        assertThat(misma.route()).isEqualTo(antes.route());

        WorkdayResponse despues = guardar(fila("D", -0.2)).get(0);
        assertThat(despues.version()).isEqualTo(2);
        assertThat(codigos(despues)).containsExactly("D", "A", "C", "B");
        assertThat(despues.route().status()).isEqualTo("READY");
        assertThat(despues.stops().get(1).id()).isEqualTo(antes.stops().get(0).id());
        assertThat(contar("workday")).isEqualTo(1);
        assertThat(contar("workday_stop")).isEqualTo(3);
        assertThat(contar("delivery")).isEqualTo(4);
    }

    @Test
    void unBorradorDeOtroCentroEsErrorDeFilaAlRevisarYAlGuardar() {
        guardar(fila("A", -0.2));
        UUID sur = centro("Sur");
        String mensaje = "El vehículo ya tiene una ruta en borrador ese día desde Norte.";

        enviarDesde(sur, List.of(fila("B", -0.3)))
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("rows[0].plate")
                .jsonPath("$.errors[0].message")
                .isEqualTo(mensaje);
        client.post()
                .uri("/workdays/preview")
                .bodyValue(Map.of("centerId", sur, "rows", List.of(fila("B", -0.3))))
                .exchange()
                .expectBody()
                .jsonPath("$.rows[0].errors[0].message")
                .isEqualTo(mensaje);
        assertThat(contar("delivery")).isEqualTo(1);
    }

    /**
     * Las dos peticiones pasan la revisión y se encuentran en el motor antes de guardar: entre
     * ambas piden {@code trazos}.
     */
    private List<Integer> aLaVez(int trazos, List<?> una, List<?> otra) {
        var llegadas = new AtomicInteger();
        motor.antesDeTrazar =
                Mono.defer(
                        () -> {
                            llegadas.incrementAndGet();
                            return Flux.interval(Duration.ofMillis(10))
                                    .filter(i -> llegadas.get() >= trazos)
                                    .next()
                                    .timeout(Duration.ofSeconds(10))
                                    .then();
                        });
        return Stream.of(una, otra)
                .map(filas -> CompletableFuture.supplyAsync(() -> estadoDe(filas)))
                .toList()
                .stream()
                .map(CompletableFuture::join)
                .toList();
    }

    private int estadoDe(List<?> filas) {
        return enviarDesde(centro, filas)
                .expectBody(String.class)
                .returnResult()
                .getStatus()
                .value();
    }

    @Test
    void dosEnviosIgualesALaVezNoDuplican() {
        List<Object> filas = List.of(fila("A", -0.2), fila("B", "PBB-1234", dias.get(0), -0.2));
        assertThat(aLaVez(4, filas, filas)).containsExactlyInAnyOrder(201, 409);

        assertThat(contar("workday")).isEqualTo(2);
        assertThat(contar("delivery")).isEqualTo(2);
        assertThat(contar("workday_stop")).isEqualTo(2);
    }

    @Test
    void dosQueSumanALaVezAlMismoBorradorNoSePisan() {
        UUID id = guardar(fila("A", -0.2)).get(0).id();

        assertThat(aLaVez(2, List.of(fila("B", -0.3)), List.of(fila("C", -0.4))))
                .containsExactlyInAnyOrder(201, 409);

        WorkdayResponse jornada = leer(id);
        assertThat(jornada.version()).isEqualTo(1);
        assertThat(codigos(jornada)).hasSize(2).contains("A");
    }

    /** El segundo vehículo falla al guardar: el primero tampoco queda. */
    @Test
    void siFallaUnaJornadaNoQuedaNinguna() {
        UUID norte = centro;
        motor.antesDeTrazar =
                db.sql(
                                """
                                INSERT INTO workday (vehicle_id, work_date, center_id,
                                  origin_location_id, departure_at, return_limit_at, service_minutes)
                                SELECT (SELECT max(id::text)::uuid FROM vehicle), :dia, :centro, l.id,
                                  now(), now() + interval '1 hour', 5
                                FROM (SELECT id FROM location LIMIT 1) l
                                ON CONFLICT DO NOTHING
                                """)
                        .bind("dia", dias.get(0))
                        .bind("centro", norte)
                        .fetch()
                        .rowsUpdated()
                        .then();
        ejecutar("INSERT INTO location (name, lat, lon) VALUES ('Norte', -0.1, -78.48)");

        enviar(fila("A", -0.2), fila("B", "PBB-1234", dias.get(0), -0.2))
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT);

        assertThat(contar("workday")).isEqualTo(1);
        assertThat(contar("delivery")).isZero();
        assertThat(contar("location")).isEqualTo(1);
    }

    @Test
    void listaPorFechaYPlacaConSusFiltros() {
        guardar(
                fila("1", "PBB-1234", dias.get(0), -0.2),
                fila("2", "PBA-1234", dias.get(1), -0.2),
                fila("3", "PBA-1234", dias.get(0), -0.2),
                fila("4", "PBA-1234", dias.get(0), -0.2),
                fila("5", "PBA-1234", dias.get(0), -0.3));
        ejecutar(
                "UPDATE vehicle SET status = 'MAINTENANCE', capacity_kg = 5"
                        + " WHERE plate = 'PBB-1234'");

        List<WorkdaySummaryResponse> todas = listar("");
        assertThat(todas)
                .extracting(j -> j.date() + " " + j.vehicle().plate())
                .containsExactly(
                        dias.get(0) + " PBA-1234",
                        dias.get(0) + " PBB-1234",
                        dias.get(1) + " PBA-1234");
        WorkdaySummaryResponse primera = todas.get(0);
        assertThat(primera.stopCount()).isEqualTo(2);
        assertThat(primera.packageCount()).isEqualTo(3);
        assertThat(primera.totalKg()).isEqualTo(30);
        assertThat(primera.routeStatus()).isEqualTo("READY");
        assertThat(primera.distanceM()).isEqualTo(3000);
        assertThat(primera.center().name()).isEqualTo("Norte");
        assertThat(primera.issues()).isEmpty();
        assertThat(todas.get(1).issues())
                .containsExactly("VEHICLE_NOT_OPERATIONAL", "OVER_CAPACITY");

        assertThat(listar("&vehicleId=" + primera.vehicle().id())).hasSize(2);
        assertThat(listar("&status=confirmed")).isEmpty();
        assertThat(listar("&status=DRAFT&vehicleId=" + todas.get(1).vehicle().id())).hasSize(1);
    }

    private List<WorkdaySummaryResponse> listar(String filtros) {
        return client.get()
                .uri("/workdays?from=" + dias.get(0) + "&to=" + dias.get(4) + filtros)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBodyList(WorkdaySummaryResponse.class)
                .returnResult()
                .getResponseBody();
    }

    @Test
    void sinFechasOConUnRangoLargoDa422() {
        Map<String, String> casos =
                Map.of(
                        "", "from",
                        "?from=2027-01-04", "to",
                        "?from=2027-01-04&to=04/01/2027", "to",
                        "?from=2027-01-04&to=2027-02-04", "to",
                        "?from=2027-01-04&to=2027-01-03", "to",
                        "?from=2027-01-04&to=2027-01-05&status=OTRO", "status");
        casos.forEach(
                (consulta, campo) ->
                        client.get()
                                .uri("/workdays" + consulta)
                                .exchange()
                                .expectStatus()
                                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                                .expectBody()
                                .jsonPath("$.field")
                                .isEqualTo(campo));
    }

    @Test
    void laCargaQuedaAuditadaConSusJornadas() {
        List<WorkdayResponse> jornadas =
                guardar(fila("A", -0.2), fila("B", "PBB-1234", dias.get(0), -0.2));

        esperarAuditoria(
                "action = 'CARGA_MASIVA' AND entity_type = 'workdays' AND entity_id IS NULL"
                        + " AND detail ->> 'ref' = 'bulk' AND jsonb_array_length(detail -> 'ids')"
                        + " = 2 AND detail -> 'ids' ? '"
                        + jornadas.get(0).id()
                        + "'",
                1);
        assertThat(contar("audit_log")).isEqualTo(1);
    }

    /** La fila se escribe después de responder. */
    private void esperarAuditoria(String donde, long esperadas) {
        long limite = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (contar("audit_log WHERE " + donde) != esperadas && System.nanoTime() < limite) {
            Thread.onSpinWait();
        }
        assertThat(contar("audit_log WHERE " + donde)).isEqualTo(esperadas);
    }

    /** 500 filas pasan de los 256 KB que WebFlux lee por defecto: 10 jornadas de 50 paradas. */
    @Test
    void caben500Filas() {
        List<Map<String, Object>> filas =
                IntStream.range(0, 500)
                        .mapToObj(
                                i -> {
                                    var fila =
                                            fila(
                                                    "P" + i,
                                                    i % 2 == 0 ? "PBA-1234" : "PBB-1234",
                                                    dias.get(i / 2 % 5),
                                                    -0.2 - i / 10_000.0);
                                    fila.put("recipient", "€".repeat(150));
                                    fila.put("address", "€".repeat(190) + i);
                                    return fila;
                                })
                        .toList();
        long desde = System.nanoTime();

        List<WorkdayResponse> jornadas = guardar(filas.toArray());

        System.out.println(
                "500 filas guardadas en " + (System.nanoTime() - desde) / 1_000_000 + " ms");
        assertThat(jornadas).hasSize(10).allMatch(j -> j.stops().size() == 50);
        assertThat(contar("delivery")).isEqualTo(500);
    }

    @Test
    void unCuerpoEnormeDa413() {
        var fila = fila("1", -0.2);
        fila.put("address", "x".repeat(LimiteDeListaConfig.BYTES_MAXIMOS));

        enviar(fila).expectStatus().isEqualTo(HttpStatus.CONTENT_TOO_LARGE);
    }

    /** Criterio 14 de P23. */
    @Test
    void elSupervisorLeePeroNoEscribe() {
        motor.caido = true;
        UUID id = guardar(fila("A", -0.2)).get(0).id();
        WebTestClient supervisor =
                client.mutate()
                        .defaultHeaders(
                                h -> {
                                    h.remove(HttpHeaders.AUTHORIZATION);
                                    h.setBearerAuth(
                                            tokens.con(EnumSet.of(Permission.VER_OPERACION)));
                                })
                        .build();

        supervisor.get().uri("/workdays/{id}", id).exchange().expectStatus().isOk();
        supervisor
                .get()
                .uri("/workdays?from=" + dias.get(0) + "&to=" + dias.get(0))
                .exchange()
                .expectStatus()
                .isOk();
        supervisor
                .post()
                .uri("/workdays/bulk")
                .bodyValue(Map.of("centerId", centro, "rows", List.of(fila("B", -0.2))))
                .exchange()
                .expectStatus()
                .isForbidden();
        supervisor
                .post()
                .uri("/workdays/{id}/route", id)
                .bodyValue(Map.of("version", 0))
                .exchange()
                .expectStatus()
                .isForbidden();
    }

    @Test
    void lasLetrasSiguenDespuesDeLaZ() {
        assertThat(Arrays.stream(new int[] {0, 25, 26, 51, 52}).mapToObj(WorkdayResponse::letra))
                .containsExactly("A", "Z", "AA", "AZ", "BA");
    }
}
