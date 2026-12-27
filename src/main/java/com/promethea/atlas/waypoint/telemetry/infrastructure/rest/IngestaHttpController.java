package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.telemetry.application.FuenteDeIngesta;
import com.promethea.atlas.waypoint.telemetry.application.IngestaHttp;
import com.promethea.atlas.waypoint.telemetry.application.SolicitudDeIngesta;
import com.promethea.atlas.waypoint.telemetry.domain.LecturaInvalidaException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferLimitException;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

/**
 * Entrada de posiciones por HTTP para celulares (Traccar Client, protocolo OsmAnd) y servidores
 * Traccar. No lleva JWT: cada ruta se autentica sola (token del dispositivo o secreto compartido).
 * Respuesta 200 sin cuerpo si la lectura se aceptó y se publicó en {@code telemetry.raw}. En {@code
 * /ingesta/osmand} también responde 200 a una lectura inválida, que se descarta: con un error, el
 * celular la reintentaría sin fin y no enviaría las siguientes. {@code /ingesta/traccar} responde
 * 200 a todo rechazo definitivo, por la misma razón.
 */
@RestController
@RequestMapping("/ingesta")
public class IngestaHttpController {

    private static final int CUERPO_MAXIMO_BYTES = 64 * 1024;
    private static final String BEARER = "Bearer ";

    private final IngestaHttp ingesta;
    private final JsonMapper json;
    private final Clock reloj;

    public IngestaHttpController(IngestaHttp ingesta, JsonMapper json, Clock reloj) {
        this.ingesta = ingesta;
        this.json = json;
        this.reloj = reloj;
    }

    @GetMapping("/osmand")
    @Operation(
            summary = "Recibe una posición por el protocolo OsmAnd (GET)",
            description =
                    "Parámetros: id (IMEI), lat, lon, timestamp (época en s o ms, ISO o"
                            + " yyyy-MM-dd HH:mm:ss; sin él, la hora del servidor), speed en"
                            + " nudos, bearing en grados, accuracy en metros; altitude y batt se"
                            + " ignoran. Token del dispositivo en el parámetro token o en"
                            + " Authorization: Bearer.")
    @ApiResponse(
            responseCode = "200",
            description = "Recibida, sin cuerpo; si es inválida, se descarta")
    @ApiResponse(responseCode = "401", description = "Falta el token o no es el del dispositivo")
    @ApiResponse(responseCode = "404", description = "Dispositivo desconocido o de baja")
    @ApiResponse(responseCode = "409", description = "Dispositivo sin vehículo asignado")
    @ApiResponse(responseCode = "429", description = "Más lecturas por minuto que el límite")
    public Mono<Void> osmandGet(ServerWebExchange intercambio) {
        return osmand(intercambio);
    }

    @PostMapping("/osmand")
    @Operation(
            summary = "Recibe una posición por el protocolo OsmAnd (POST)",
            description =
                    "Los mismos parámetros que el GET, en la query o en un formulario, o el JSON"
                            + " de Traccar Client: {device_id, location: {timestamp ISO, coords:"
                            + " {latitude, longitude, speed en m/s, heading, accuracy}}}.")
    @ApiResponse(
            responseCode = "200",
            description = "Recibida, sin cuerpo; si es inválida, se descarta")
    @ApiResponse(responseCode = "401", description = "Falta el token o no es el del dispositivo")
    @ApiResponse(responseCode = "404", description = "Dispositivo desconocido o de baja")
    @ApiResponse(responseCode = "409", description = "Dispositivo sin vehículo asignado")
    @ApiResponse(responseCode = "429", description = "Más lecturas por minuto que el límite")
    public Mono<Void> osmandPost(ServerWebExchange intercambio) {
        return osmand(intercambio);
    }

    @PostMapping("/traccar")
    @Operation(
            summary = "Recibe el reenvío JSON de un servidor Traccar",
            description =
                    "Cuerpo {position: {fixTime, latitude, longitude, speed en nudos, course,"
                            + " accuracy}, device: {uniqueId}}. Se autentica con la cabecera"
                            + " X-Waypoint-Secreto; sin secreto configurado en el servidor, 503."
                            + " Lo que repetir no arregla (dispositivo desconocido, de baja o sin"
                            + " vehículo, datos imposibles) responde 200 y se descarta, para que"
                            + " el reenvío no lo reintente.")
    @ApiResponse(responseCode = "200", description = "Recibida, sin cuerpo; publicada o descartada")
    @ApiResponse(responseCode = "401", description = "Falta el secreto o no coincide")
    @ApiResponse(responseCode = "429", description = "Más lecturas por minuto que el límite")
    @ApiResponse(responseCode = "503", description = "El secreto de Traccar no está configurado")
    public Mono<Void> traccar(
            @RequestHeader(name = IngestaHttp.CABECERA_SECRETO, required = false)
                    @Nullable String secreto,
            @RequestBody(required = false) @Nullable Mono<String> cuerpo) {
        Mono<String> texto = cuerpo == null ? Mono.just("") : cuerpo.defaultIfEmpty("");
        return texto.flatMap(
                t ->
                        ingesta.deTraccar(
                                secreto,
                                () -> TraccarForwardParser.parsear(t, json, reloj.instant())));
    }

    private Mono<Void> osmand(ServerWebExchange intercambio) {
        var peticion = intercambio.getRequest();
        MediaType tipo = peticion.getHeaders().getContentType();
        if (tipo != null && MediaType.APPLICATION_JSON.isCompatibleWith(tipo)) {
            String token = tokenDe(intercambio, peticion.getQueryParams().toSingleValueMap());
            return leerCuerpo(intercambio)
                    .flatMap(
                            cuerpo ->
                                    ingesta.conToken(
                                            FuenteDeIngesta.OSMAND,
                                            token,
                                            () ->
                                                    OsmAndParser.deJson(
                                                            cuerpo, json, reloj.instant())));
        }
        return intercambio
                .getFormData()
                .flatMap(
                        formulario -> {
                            Map<String, String> parametros = parametros(intercambio, formulario);
                            Supplier<SolicitudDeIngesta> solicitud =
                                    () -> OsmAndParser.deParametros(parametros, reloj.instant());
                            return ingesta.conToken(
                                    FuenteDeIngesta.OSMAND,
                                    tokenDe(intercambio, parametros),
                                    solicitud);
                        });
    }

    /** La query manda sobre el formulario si un nombre está en los dos. */
    private static Map<String, String> parametros(
            ServerWebExchange intercambio, MultiValueMap<String, String> formulario) {
        Map<String, String> todos = new HashMap<>(formulario.toSingleValueMap());
        todos.putAll(intercambio.getRequest().getQueryParams().toSingleValueMap());
        return todos;
    }

    /** Parámetro {@code token} o, si no está, {@code Authorization: Bearer}. */
    private static @Nullable String tokenDe(
            ServerWebExchange intercambio, Map<String, String> parametros) {
        String enParametro = parametros.get("token");
        if (enParametro != null && !enParametro.isBlank()) {
            return enParametro;
        }
        String cabecera = intercambio.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        return cabecera != null && cabecera.regionMatches(true, 0, BEARER, 0, BEARER.length())
                ? cabecera.substring(BEARER.length()).trim()
                : null;
    }

    private static Mono<String> leerCuerpo(ServerWebExchange intercambio) {
        return DataBufferUtils.join(intercambio.getRequest().getBody(), CUERPO_MAXIMO_BYTES)
                .map(IngestaHttpController::aTexto)
                .defaultIfEmpty("")
                .onErrorMap(
                        DataBufferLimitException.class,
                        e -> new LecturaInvalidaException("El cuerpo es demasiado grande"));
    }

    private static String aTexto(DataBuffer buffer) {
        try {
            byte[] bytes = new byte[buffer.readableByteCount()];
            buffer.read(bytes);
            return new String(bytes, StandardCharsets.UTF_8);
        } finally {
            DataBufferUtils.release(buffer);
        }
    }
}
