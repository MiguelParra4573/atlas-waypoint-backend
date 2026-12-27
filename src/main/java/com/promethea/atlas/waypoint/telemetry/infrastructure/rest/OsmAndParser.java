package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.telemetry.application.SolicitudDeIngesta;
import com.promethea.atlas.waypoint.telemetry.domain.LecturaDeDispositivo;
import com.promethea.atlas.waypoint.telemetry.domain.LecturaInvalidaException;
import java.time.Instant;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Traduce el protocolo OsmAnd de Traccar a una {@link SolicitudDeIngesta}. Hay dos formas, las dos
 * de https://www.traccar.org/osmand/ y del decodificador de Traccar:
 *
 * <ul>
 *   <li>Parámetros (query o formulario): {@code id} o {@code deviceid}, {@code lat} y {@code lon}
 *       (o {@code location=lat,lon}), {@code timestamp}, {@code speed} en nudos, {@code bearing} o
 *       {@code heading} en grados, {@code accuracy} en metros. {@code altitude} y {@code batt} se
 *       aceptan y se ignoran: el contrato de {@code telemetry.raw} no los lleva.
 *   <li>JSON de Traccar Client moderno: {@code device_id} y {@code location} con {@code timestamp}
 *       ISO, {@code coords} ({@code latitude}, {@code longitude}, {@code speed} en m/s, {@code
 *       heading}, {@code accuracy}) y {@code battery.level}.
 * </ul>
 *
 * Sin hora, usa la del servidor, como Traccar. Sin coordenadas no hay lectura: 422.
 */
final class OsmAndParser {

    private OsmAndParser() {}

    static SolicitudDeIngesta deParametros(Map<String, String> parametros, Instant ahora) {
        String id = primero(parametros, "id", "deviceid");
        if (id == null) {
            throw new LecturaInvalidaException("Falta el identificador (id)");
        }
        try {
            return deParametrosDe(id.trim(), parametros, ahora);
        } catch (LecturaInvalidaException e) {
            throw e.delDispositivo(id.trim());
        }
    }

    private static SolicitudDeIngesta deParametrosDe(
            String id, Map<String, String> parametros, Instant ahora) {
        double[] coordenadas = coordenadas(parametros);
        String hora = parametros.get("timestamp");
        Double nudos = numero(parametros, "speed");
        return new SolicitudDeIngesta(
                id,
                LecturaDeDispositivo.de(
                        hora == null || hora.isBlank() ? ahora : MarcasDeTiempo.aInstante(hora),
                        coordenadas[0],
                        coordenadas[1],
                        nudos == null ? null : LecturaDeDispositivo.nudosAKmh(nudos),
                        numero(parametros, "bearing", "heading"),
                        numero(parametros, "accuracy")));
    }

    static SolicitudDeIngesta deJson(String cuerpo, JsonMapper json, Instant ahora) {
        JsonNode raiz;
        try {
            raiz = json.readTree(cuerpo);
        } catch (JacksonException e) {
            throw new LecturaInvalidaException("El cuerpo no es un JSON válido");
        }
        String id = texto(raiz.path("device_id"));
        if (id == null) {
            throw new LecturaInvalidaException("Falta device_id");
        }
        try {
            return deUbicacion(id, raiz.path("location"), ahora);
        } catch (LecturaInvalidaException e) {
            throw e.delDispositivo(id);
        }
    }

    private static SolicitudDeIngesta deUbicacion(String id, JsonNode ubicacion, Instant ahora) {
        JsonNode coords = ubicacion.path("coords");
        Double lat = numero(coords.path("latitude"));
        Double lon = numero(coords.path("longitude"));
        if (lat == null || lon == null) {
            throw new LecturaInvalidaException("Faltan location.coords.latitude y longitude");
        }
        String hora = texto(ubicacion.path("timestamp"));
        Double metrosPorSegundo = numero(coords.path("speed"));
        return new SolicitudDeIngesta(
                id,
                LecturaDeDispositivo.de(
                        hora == null ? ahora : MarcasDeTiempo.aInstante(hora),
                        lat,
                        lon,
                        metrosPorSegundo == null || metrosPorSegundo < 0
                                ? null
                                : LecturaDeDispositivo.metrosPorSegundoAKmh(metrosPorSegundo),
                        numero(coords.path("heading")),
                        numero(coords.path("accuracy"))));
    }

    private static double[] coordenadas(Map<String, String> parametros) {
        Double lat = numero(parametros, "lat");
        Double lon = numero(parametros, "lon");
        String ubicacion = parametros.get("location");
        if ((lat == null || lon == null) && ubicacion != null) {
            String[] partes = ubicacion.split(",", -1);
            if (partes.length == 2) {
                lat = aNumero("location", partes[0]);
                lon = aNumero("location", partes[1]);
            }
        }
        if (lat == null || lon == null) {
            throw new LecturaInvalidaException("Faltan lat y lon");
        }
        return new double[] {lat, lon};
    }

    private static @Nullable String primero(Map<String, String> parametros, String... nombres) {
        for (String nombre : nombres) {
            String valor = parametros.get(nombre);
            if (valor != null && !valor.isBlank()) {
                return valor;
            }
        }
        return null;
    }

    private static @Nullable Double numero(Map<String, String> parametros, String... nombres) {
        String valor = primero(parametros, nombres);
        return valor == null ? null : aNumero(nombres[0], valor);
    }

    private static Double aNumero(String nombre, String valor) {
        try {
            return Double.valueOf(valor.trim());
        } catch (NumberFormatException e) {
            throw new LecturaInvalidaException("El valor de " + nombre + " no es un número");
        }
    }

    private static @Nullable String texto(JsonNode nodo) {
        if (nodo.isMissingNode() || nodo.isNull()) {
            return null;
        }
        String valor = nodo.asString();
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    static @Nullable Double numero(JsonNode nodo) {
        if (nodo.isMissingNode() || nodo.isNull()) {
            return null;
        }
        if (nodo.isNumber()) {
            return nodo.doubleValue();
        }
        String valor = nodo.asString();
        return valor == null || valor.isBlank() ? null : aNumero("campo", valor);
    }
}
