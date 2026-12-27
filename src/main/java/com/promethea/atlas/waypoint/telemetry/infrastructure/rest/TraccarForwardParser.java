package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.telemetry.application.SolicitudDeIngesta;
import com.promethea.atlas.waypoint.telemetry.domain.LecturaDeDispositivo;
import com.promethea.atlas.waypoint.telemetry.domain.LecturaInvalidaException;
import java.time.Instant;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Traduce el reenvío JSON del servidor Traccar ({@code forward.type=json}): un objeto con {@code
 * position} y {@code device}. De {@code position} se leen {@code fixTime} (ISO o época), {@code
 * latitude}, {@code longitude}, {@code speed} en nudos, {@code course} en grados y {@code accuracy}
 * en metros; de {@code device}, {@code uniqueId}, que es el IMEI registrado aquí.
 */
final class TraccarForwardParser {

    private TraccarForwardParser() {}

    static SolicitudDeIngesta parsear(String cuerpo, JsonMapper json, Instant ahora) {
        JsonNode raiz;
        try {
            raiz = json.readTree(cuerpo);
        } catch (JacksonException e) {
            throw new LecturaInvalidaException("El cuerpo no es un JSON válido");
        }
        JsonNode posicion = raiz.path("position");
        JsonNode dispositivo = raiz.path("device");
        String uniqueId = texto(dispositivo.path("uniqueId"));
        if (uniqueId == null) {
            throw new LecturaInvalidaException("Falta device.uniqueId");
        }
        try {
            return solicitudDe(uniqueId, posicion, ahora);
        } catch (LecturaInvalidaException e) {
            throw e.delDispositivo(uniqueId);
        }
    }

    private static SolicitudDeIngesta solicitudDe(
            String uniqueId, JsonNode posicion, Instant ahora) {
        Double lat = OsmAndParser.numero(posicion.path("latitude"));
        Double lon = OsmAndParser.numero(posicion.path("longitude"));
        if (lat == null || lon == null) {
            throw new LecturaInvalidaException("Faltan position.latitude y longitude");
        }
        String hora = texto(posicion.path("fixTime"));
        Double nudos = OsmAndParser.numero(posicion.path("speed"));
        return new SolicitudDeIngesta(
                uniqueId,
                LecturaDeDispositivo.de(
                        hora == null ? ahora : MarcasDeTiempo.aInstante(hora),
                        lat,
                        lon,
                        nudos == null ? null : LecturaDeDispositivo.nudosAKmh(nudos),
                        OsmAndParser.numero(posicion.path("course")),
                        OsmAndParser.numero(posicion.path("accuracy"))));
    }

    private static @Nullable String texto(JsonNode nodo) {
        if (nodo.isMissingNode() || nodo.isNull()) {
            return null;
        }
        String valor = nodo.asString();
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
