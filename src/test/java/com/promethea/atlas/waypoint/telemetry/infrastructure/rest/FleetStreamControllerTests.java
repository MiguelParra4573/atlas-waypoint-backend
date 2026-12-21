package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.security.domain.Permission;
import com.promethea.atlas.waypoint.telemetry.application.EventosDeFlota;
import com.promethea.atlas.waypoint.telemetry.domain.EventoDeFlota;
import com.promethea.atlas.waypoint.telemetry.domain.TipoDeEventoDeFlota;
import java.time.Duration;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

/**
 * GET /fleet/stream por HTTP, con la cadena de seguridad real. El sink es el bean de la aplicación,
 * compartido entre pruebas: por eso cada prueba toma como punto de partida el último id publicado,
 * y nunca un id fijo.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class FleetStreamControllerTests {

    private static final ParameterizedTypeReference<ServerSentEvent<EventoDeFlotaResponse>> SSE =
            new ParameterizedTypeReference<>() {};

    @Autowired WebTestClient client;
    @Autowired EventosDeFlota eventos;
    @Autowired TokensDePrueba tokens;

    private static EventoDeFlota posicion(UUID vehiculo) {
        return EventoDeFlota.nuevo(TipoDeEventoDeFlota.POSICION, vehiculo, Map.of("lat", 1));
    }

    /** Publica un evento de relleno y devuelve su id: lo que venga después es de esta prueba. */
    private long ultimoPublicado() {
        var visto = new AtomicLong();
        Disposable sonda = eventos.suscribir(null).subscribe(evento -> visto.set(evento.id()));
        eventos.publicar(posicion(UUID.randomUUID()));
        sonda.dispose();
        return visto.get();
    }

    private Flux<ServerSentEvent<EventoDeFlotaResponse>> abrir(
            String token, @Nullable Long ultimoId) {
        return client.mutate()
                .responseTimeout(Duration.ofSeconds(10))
                .build()
                .get()
                .uri("/fleet/stream")
                .headers(
                        cabeceras -> {
                            cabeceras.setBearerAuth(token);
                            if (ultimoId != null) {
                                cabeceras.set("Last-Event-ID", String.valueOf(ultimoId));
                            }
                        })
                .accept(MediaType.TEXT_EVENT_STREAM)
                .exchange()
                .expectStatus()
                .isOk()
                .returnResult(SSE)
                .getResponseBody();
    }

    /** Sin el comentario de apertura: solo los eventos con datos. */
    private Flux<ServerSentEvent<EventoDeFlotaResponse>> eventosDe(
            String token, @Nullable Long ultimoId) {
        return abrir(token, ultimoId).filter(sse -> sse.data() != null);
    }

    private static EventoDeFlotaResponse datos(ServerSentEvent<EventoDeFlotaResponse> sse) {
        return Objects.requireNonNull(sse.data());
    }

    @Test
    void sinTokenDevuelve401() {
        client.mutate()
                .defaultHeaders(cabeceras -> cabeceras.remove(HttpHeaders.AUTHORIZATION))
                .build()
                .get()
                .uri("/fleet/stream")
                .accept(MediaType.TEXT_EVENT_STREAM)
                .exchange()
                .expectStatus()
                .isUnauthorized()
                .expectHeader()
                .valueEquals(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
    }

    @Test
    void cadaEventoLlegaConSuId() {
        UUID vehiculo = UUID.randomUUID();
        long desde = ultimoPublicado();
        var publicadoEn = new AtomicLong();

        StepVerifier.create(abrir(tokens.conTodos(), desde))
                .expectNextMatches(sse -> "abierto".equals(sse.comment()) && sse.data() == null)
                .then(
                        () -> {
                            publicadoEn.set(System.nanoTime());
                            eventos.publicar(posicion(vehiculo));
                        })
                .assertNext(
                        sse -> {
                            assertThat(Duration.ofNanos(System.nanoTime() - publicadoEn.get()))
                                    .isLessThan(Duration.ofSeconds(1));
                            assertThat(sse.id()).isEqualTo(String.valueOf(desde + 1));
                            assertThat(sse.event()).isEqualTo("position");
                            assertThat(datos(sse).schemaVersion()).isEqualTo(1);
                            assertThat(datos(sse).tipo()).isEqualTo("position");
                            assertThat(datos(sse).vehicleId()).isEqualTo(vehiculo);
                        })
                .thenCancel()
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void conLastEventIdNoRepiteLoYaVisto() {
        UUID segundo = UUID.randomUUID();
        long desde = ultimoPublicado();
        eventos.publicar(posicion(UUID.randomUUID()));
        eventos.publicar(posicion(segundo));

        StepVerifier.create(eventosDe(tokens.conTodos(), desde + 1))
                .assertNext(
                        sse -> {
                            assertThat(sse.id()).isEqualTo(String.valueOf(desde + 2));
                            assertThat(datos(sse).vehicleId()).isEqualTo(segundo);
                        })
                .thenCancel()
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void unSupervisorVeLoMismo() {
        long desde = ultimoPublicado();
        eventos.publicar(posicion(UUID.randomUUID()));
        String supervisor = tokens.con(EnumSet.of(Permission.VER_OPERACION));

        ServerSentEvent<EventoDeFlotaResponse> conTodos =
                eventosDe(tokens.conTodos(), desde).blockFirst(Duration.ofSeconds(5));
        ServerSentEvent<EventoDeFlotaResponse> soloVer =
                eventosDe(supervisor, desde).blockFirst(Duration.ofSeconds(5));

        assertThat(soloVer).isNotNull();
        assertThat(conTodos).isNotNull();
        assertThat(soloVer.id()).isEqualTo(conTodos.id());
        assertThat(datos(soloVer)).isEqualTo(datos(conTodos));
    }

    @Test
    void elStreamSeCierraAlVencerElToken() {
        String token = tokens.queVenceEn(Duration.ofSeconds(3));
        long inicio = System.nanoTime();

        StepVerifier.create(abrir(token, null))
                .thenConsumeWhile(sse -> true)
                .expectComplete()
                .verify(Duration.ofSeconds(8));

        assertThat(Duration.ofNanos(System.nanoTime() - inicio))
                .isBetween(Duration.ofSeconds(2), Duration.ofSeconds(4));
    }
}
