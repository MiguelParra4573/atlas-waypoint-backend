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
import java.time.Duration;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

/** Lo común a las pruebas de jornadas por HTTP: Postgres real y un motor de rutas falso. */
@Import({TestcontainersConfiguration.class, JornadasPorApi.ConMotorFalso.class})
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient(timeout = "PT60S")
abstract class JornadasPorApi {

    /** Las paradas están en línea: el orden corto es de la más cercana a la más lejana. */
    static class MotorFalso implements MotorDeRutas {
        volatile boolean caido;

        /** Con la distancia de verdad en el trazo, en vez de 1 km por tramo. */
        volatile boolean aEscala;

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
                                    .mapToObj(
                                            i ->
                                                    aEscala
                                                            ? entre(
                                                                    recorrido.get(i - 1),
                                                                    recorrido.get(i))
                                                            : new Tramo("calles" + i, 1000, 600))
                                    .toList()));
        }

        /** Un metro por segundo, sobre la línea de norte a sur. */
        private static Tramo entre(Coordenada a, Coordenada b) {
            int metros = (int) Math.round(1e4 * Math.abs(a.latitud() - b.latitud()));
            return new Tramo(a.latitud() + " a " + b.latitud(), metros, metros);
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

    UUID centro;
    List<LocalDate> dias;

    @BeforeEach
    void prepararJornadas() {
        limpiador.limpiar();
        motor.caido = false;
        motor.aEscala = false;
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

    UUID centro(String nombre) {
        return uno(
                "INSERT INTO distribution_center (name, lat, lon) VALUES ('"
                        + nombre
                        + "', -0.1, -78.48) RETURNING id");
    }

    UUID vehiculo(String placa) {
        return uno(
                "INSERT INTO vehicle (plate, type, capacity_kg, status) VALUES ('"
                        + placa
                        + "', 'TRUCK', 1000, 'IDLE') RETURNING id");
    }

    UUID uno(String sql) {
        return db.sql(sql).mapValue(UUID.class).one().block(Duration.ofSeconds(10));
    }

    void ejecutar(String sql) {
        db.sql(sql).then().block(Duration.ofSeconds(10));
    }

    long contar(String tabla) {
        return db.sql("SELECT count(*) FROM " + tabla).mapValue(Long.class).one().block();
    }

    Map<String, Object> fila(String codigo, double lat) {
        return fila(codigo, "PBA-1234", dias.get(0), lat);
    }

    static Map<String, Object> fila(String codigo, String placa, LocalDate dia, double lat) {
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

    WebTestClient.ResponseSpec enviar(Object... filas) {
        return enviarDesde(centro, List.of(filas));
    }

    WebTestClient.ResponseSpec enviarDesde(UUID desde, List<?> filas) {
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

    List<WorkdayResponse> guardar(Object... filas) {
        return enviar(filas)
                .expectStatus()
                .isCreated()
                .expectBody(WorkdayBulkResponse.class)
                .returnResult()
                .getResponseBody()
                .workdays();
    }

    WorkdayResponse leer(UUID id) {
        return client.get()
                .uri("/workdays/{id}", id)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(WorkdayResponse.class)
                .returnResult()
                .getResponseBody();
    }

    WebTestClient.ResponseSpec reintentar(UUID id, int version) {
        return client.post()
                .uri("/workdays/{id}/route", id)
                .bodyValue(Map.of("version", version))
                .exchange();
    }

    static List<String> codigos(WorkdayResponse jornada) {
        return jornada.stops().stream()
                .flatMap(parada -> parada.packages().stream())
                .map(WorkdayResponse.Parcel::code)
                .toList();
    }

    /** La fila se escribe después de responder. */
    void esperarAuditoria(String donde, long esperadas) {
        long limite = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (contar("audit_log WHERE " + donde) != esperadas && System.nanoTime() < limite) {
            Thread.onSpinWait();
        }
        assertThat(contar("audit_log WHERE " + donde)).isEqualTo(esperadas);
    }

    static final String CAMBIO =
            "La ruta cambió mientras tanto. Vuelve a cargarla y repite el cambio.";

    static WorkdayResponse jornada(WebTestClient.ResponseSpec respuesta) {
        return respuesta
                .expectStatus()
                .isOk()
                .expectBody(WorkdayResponse.class)
                .returnResult()
                .getResponseBody();
    }

    static void conflicto(WebTestClient.ResponseSpec respuesta, String mensaje) {
        respuesta
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT)
                .expectBody()
                .jsonPath("$.detail")
                .isEqualTo(mensaje);
    }
}
