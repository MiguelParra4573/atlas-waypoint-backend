package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.RedisDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.telemetry.application.PublicadorDeTelemetria;
import com.promethea.atlas.waypoint.telemetry.infrastructure.rest.FlotaDePrueba.Dispositivo;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

/**
 * El 429 por dispositivo de {@code /ingesta/osmand} y {@code /ingesta/traccar}, con Redis real y un
 * tope de 2 por minuto.
 */
@Import({TestcontainersConfiguration.class, RedisDePrueba.class})
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "waypoint.rate-limit.activo=true",
            "waypoint.ingesta.limite-por-dispositivo=2",
            "waypoint.ingesta.traccar-secreto=secreto-de-las-pruebas"
        })
@AutoConfigureWebTestClient
class IngestaHttpLimiteTests {

    private static final String IMEI = "490154203237518";

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired ReactiveStringRedisTemplate redis;
    @MockitoBean PublicadorDeTelemetria publicador;

    private WebTestClient dispositivoClient;
    private Dispositivo dispositivo;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        redis.keys("ratelimit:*").flatMap(redis::delete).blockLast();
        reset(publicador);
        when(publicador.publicar(any(), any())).thenReturn(Mono.empty());
        dispositivoClient = FlotaDePrueba.sinJwt(client);
        dispositivo = FlotaDePrueba.completo(client, IMEI, "ABC-003");
    }

    private WebTestClient.ResponseSpec enviar() {
        return dispositivoClient
                .get()
                .uri(
                        "/ingesta/osmand?id=%s&lat=1&lon=2&timestamp=%d&token=%s"
                                .formatted(
                                        IMEI, Instant.now().getEpochSecond(), dispositivo.token()))
                .exchange();
    }

    @Test
    void laTerceraLecturaDelMinutoDa429ConRetryAfter() {
        enviar().expectStatus().isOk();
        enviar().expectStatus().isOk();

        enviar().expectStatus().isEqualTo(429).expectHeader().exists("Retry-After");
        client.get()
                .uri("/gps-devices/{id}/connection", dispositivo.id())
                .exchange()
                .expectBody()
                .jsonPath("$.lastRejection.reason")
                .isEqualTo("DEMASIADAS_LECTURAS")
                .jsonPath("$.lastSignal.source")
                .isEqualTo("CELULAR");
    }

    @Test
    void laPasarelaTambienRecibe429ParaQueReintente() {
        enviar().expectStatus().isOk();
        enviar().expectStatus().isOk();

        dispositivoClient
                .post()
                .uri("/ingesta/traccar")
                .header("X-Waypoint-Secreto", "secreto-de-las-pruebas")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(
                        """
                        {"position":{"latitude":1,"longitude":2},"device":{"uniqueId":"%s"}}
                        """
                                .formatted(IMEI))
                .exchange()
                .expectStatus()
                .isEqualTo(429);
    }
}
