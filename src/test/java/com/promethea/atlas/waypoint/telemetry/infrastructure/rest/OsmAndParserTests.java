package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.promethea.atlas.waypoint.telemetry.application.SolicitudDeIngesta;
import com.promethea.atlas.waypoint.telemetry.domain.LecturaInvalidaException;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class OsmAndParserTests {

    private static final Instant AHORA = Instant.parse("2026-12-20T10:00:00Z");
    private static final String IMEI = "490154203237518";
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void parametrosConVelocidadEnNudosYHoraEnSegundos() {
        SolicitudDeIngesta s =
                OsmAndParser.deParametros(
                        Map.of(
                                "id", IMEI,
                                "lat", "-12.05",
                                "lon", "-77.04",
                                "timestamp", "1797760800",
                                "speed", "10",
                                "bearing", "450",
                                "accuracy", "12.5",
                                "altitude", "2300",
                                "batt", "81"),
                        AHORA);

        assertThat(s.imei()).isEqualTo(IMEI);
        assertThat(s.lectura().ts()).isEqualTo(Instant.parse("2026-12-20T10:00:00Z"));
        assertThat(s.lectura().lat()).isEqualTo(-12.05);
        assertThat(s.lectura().lon()).isEqualTo(-77.04);
        assertThat(s.lectura().speedKmh()).isEqualTo(18.52);
        assertThat(s.lectura().headingDeg()).isEqualTo(90);
        assertThat(s.lectura().precisionM()).isEqualTo(12.5);
    }

    @Test
    void deviceidYHeadingSonAlias() {
        SolicitudDeIngesta s =
                OsmAndParser.deParametros(
                        Map.of(
                                "deviceid", IMEI,
                                "lat", "1",
                                "lon", "2",
                                "heading", "45"),
                        AHORA);

        assertThat(s.imei()).isEqualTo(IMEI);
        assertThat(s.lectura().headingDeg()).isEqualTo(45);
    }

    @Test
    void locationReemplazaALatYLon() {
        SolicitudDeIngesta s =
                OsmAndParser.deParametros(Map.of("id", IMEI, "location", "-12.05,-77.04"), AHORA);

        assertThat(s.lectura().lat()).isEqualTo(-12.05);
        assertThat(s.lectura().lon()).isEqualTo(-77.04);
    }

    @Test
    void sinHoraUsaLaDelServidorYSinVelocidadCero() {
        SolicitudDeIngesta s =
                OsmAndParser.deParametros(Map.of("id", IMEI, "lat", "1", "lon", "2"), AHORA);

        assertThat(s.lectura().ts()).isEqualTo(AHORA);
        assertThat(s.lectura().speedKmh()).isZero();
        assertThat(s.lectura().precisionM()).isNull();
    }

    @Test
    void sinIdSinCoordenadasONumeroInvalidoEs422() {
        assertThatThrownBy(() -> OsmAndParser.deParametros(Map.of("lat", "1", "lon", "2"), AHORA))
                .isInstanceOf(LecturaInvalidaException.class);
        assertThatThrownBy(() -> OsmAndParser.deParametros(Map.of("id", IMEI, "lat", "1"), AHORA))
                .isInstanceOf(LecturaInvalidaException.class);
        assertThatThrownBy(
                        () ->
                                OsmAndParser.deParametros(
                                        Map.of("id", IMEI, "lat", "norte", "lon", "2"), AHORA))
                .isInstanceOf(LecturaInvalidaException.class)
                .hasMessageContaining("lat");
    }

    @Test
    void jsonDeTraccarClientConVelocidadEnMetrosPorSegundo() {
        String cuerpo =
                """
                {"device_id":"%s","location":{"timestamp":"2026-12-20T10:00:00.000Z",
                "coords":{"latitude":-12.05,"longitude":-77.04,"speed":10,"heading":90,
                "accuracy":8.5,"altitude":2300},"battery":{"level":0.81,"is_charging":false}}}
                """
                        .formatted(IMEI);

        SolicitudDeIngesta s = OsmAndParser.deJson(cuerpo, json, AHORA);

        assertThat(s.imei()).isEqualTo(IMEI);
        assertThat(s.lectura().ts()).isEqualTo(Instant.parse("2026-12-20T10:00:00Z"));
        assertThat(s.lectura().lat()).isEqualTo(-12.05);
        assertThat(s.lectura().speedKmh()).isEqualTo(36.0);
        assertThat(s.lectura().headingDeg()).isEqualTo(90);
        assertThat(s.lectura().precisionM()).isEqualTo(8.5);
    }

    @Test
    void jsonConVelocidadDesconocidaNegativaQuedaEnCero() {
        String cuerpo =
                """
                {"device_id":"%s","location":{"coords":{"latitude":1,"longitude":2,"speed":-1}}}
                """
                        .formatted(IMEI);

        SolicitudDeIngesta s = OsmAndParser.deJson(cuerpo, json, AHORA);

        assertThat(s.lectura().speedKmh()).isZero();
        assertThat(s.lectura().ts()).isEqualTo(AHORA);
    }

    @Test
    void jsonSinDeviceIdSinCoordenadasOMalFormadoEs422() {
        assertThatThrownBy(
                        () ->
                                OsmAndParser.deJson(
                                        "{\"location\":{\"coords\":{\"latitude\":1,\"longitude\":2}}}",
                                        json,
                                        AHORA))
                .isInstanceOf(LecturaInvalidaException.class);
        assertThatThrownBy(() -> OsmAndParser.deJson("{\"device_id\":\"1\"}", json, AHORA))
                .isInstanceOf(LecturaInvalidaException.class);
        assertThatThrownBy(() -> OsmAndParser.deJson("{no es json", json, AHORA))
                .isInstanceOf(LecturaInvalidaException.class);
    }
}
