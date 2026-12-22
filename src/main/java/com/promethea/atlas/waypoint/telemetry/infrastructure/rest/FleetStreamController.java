package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.common.ratelimit.LimitadorDeTasa;
import com.promethea.atlas.waypoint.common.ratelimit.RateLimitProperties;
import com.promethea.atlas.waypoint.telemetry.application.StreamDeFlota;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.time.Clock;
import java.time.Duration;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

/**
 * Stream SSE de la flota (P11). Cada evento lleva su id: si la conexión se corta, el navegador
 * reconecta con {@code Last-Event-ID} y recibe lo que se perdió dentro de la ventana del sink. El
 * stream se cierra al vencer el token (G-WPT-015) y el navegador lo reabre tras el refresh.
 *
 * <p>Abre con un comentario SSE: sin él WebFlux no manda las cabeceras hasta el primer evento, y el
 * navegador no sabe que la conexión está abierta. El cliente ignora los comentarios.
 */
@RestController
public class FleetStreamController {

    private final StreamDeFlota stream;
    private final Clock clock;

    private final LimitadorDeTasa limitador;
    private final RateLimitProperties limites;

    public FleetStreamController(
            StreamDeFlota stream,
            Clock clock,
            LimitadorDeTasa limitador,
            RateLimitProperties limites) {
        this.stream = stream;
        this.clock = clock;
        this.limitador = limitador;
        this.limites = limites;
    }

    @GetMapping(path = "/fleet/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(
            summary = "Stream de la flota",
            description =
                    "Eventos SSE de posición, entrega y alerta, cada uno con id. Con Last-Event-ID"
                            + " reenvía lo publicado después de ese id en los últimos 30 s. Se"
                            + " cierra al vencer el token.")
    @ApiResponse(responseCode = "200", description = "OK: text/event-stream")
    @ApiResponse(responseCode = "401", description = "No autorizado: falta token")
    @ApiResponse(responseCode = "403", description = "Prohibido: falta permiso VER_OPERACION")
    @ApiResponse(
            responseCode = "429",
            description = "Demasiadas aperturas por usuario: code RATE_LIMITED, Retry-After")
    public Flux<ServerSentEvent<EventoDeFlotaResponse>> stream(
            @RequestHeader(name = "Last-Event-ID", required = false) @Nullable Long ultimoId,
            @AuthenticationPrincipal Jwt jwt) {
        Duration vigencia =
                Duration.between(clock.instant(), Objects.requireNonNull(jwt.getExpiresAt()));
        Flux<ServerSentEvent<EventoDeFlotaResponse>> eventos =
                Flux.defer(() -> stream.abrir(ultimoId))
                        .take(vigencia)
                        .map(
                                evento ->
                                        ServerSentEvent.<EventoDeFlotaResponse>builder()
                                                .id(String.valueOf(evento.id()))
                                                .event(evento.tipo().nombre())
                                                .data(EventoDeFlotaResponse.desde(evento))
                                                .build())
                        .startWith(
                                ServerSentEvent.<EventoDeFlotaResponse>builder()
                                        .comment("abierto")
                                        .build());
        // El límite va antes del comentario de apertura: ese primer elemento confirma el 200.
        return limitador
                .exigir("stream:" + jwt.getSubject(), limites.streamPorUsuario())
                .thenMany(eventos);
    }
}
