package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.promethea.atlas.waypoint.telemetry.application.SolicitudDeIngesta;
import com.promethea.atlas.waypoint.telemetry.domain.LecturaInvalidaException;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class TraccarForwardParserTests {

    private static final Instant AHORA = Instant.parse("2026-12-20T10:00:00Z");
    private static final String IMEI = "490154203237518";
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void parseaPositionYDeviceConVelocidadEnNudos() {
        String cuerpo =
                """
                {"position":{"id":7,"deviceId":3,"fixTime":"2026-12-20T10:00:00.000+00:00",
                "valid":true,"latitude":-12.05,"longitude":-77.04,"speed":10.0,"course":270,
                "accuracy":6,"attributes":{"batteryLevel":80}},
                "device":{"id":3,"name":"Camión 1","uniqueId":"%s"}}
                """
                        .formatted(IMEI);

        SolicitudDeIngesta s = TraccarForwardParser.parsear(cuerpo, json, AHORA);

        assertThat(s.imei()).isEqualTo(IMEI);
        assertThat(s.lectura().ts()).isEqualTo(Instant.parse("2026-12-20T10:00:00Z"));
        assertThat(s.lectura().lat()).isEqualTo(-12.05);
        assertThat(s.lectura().lon()).isEqualTo(-77.04);
        assertThat(s.lectura().speedKmh()).isEqualTo(18.52);
        assertThat(s.lectura().headingDeg()).isEqualTo(270);
        assertThat(s.lectura().precisionM()).isEqualTo(6);
    }

    @Test
    void fixTimeComoEpocaEnMilisegundos() {
        String cuerpo =
                """
                {"position":{"fixTime":1797760800000,"latitude":1,"longitude":2},
                "device":{"uniqueId":"%s"}}
                """
                        .formatted(IMEI);

        assertThat(TraccarForwardParser.parsear(cuerpo, json, AHORA).lectura().ts())
                .isEqualTo(Instant.parse("2026-12-20T10:00:00Z"));
    }

    @Test
    void sinUniqueIdSinCoordenadasOMalFormadoEs422() {
        assertThatThrownBy(
                        () ->
                                TraccarForwardParser.parsear(
                                        "{\"position\":{\"latitude\":1,\"longitude\":2}}",
                                        json,
                                        AHORA))
                .isInstanceOf(LecturaInvalidaException.class);
        assertThatThrownBy(
                        () ->
                                TraccarForwardParser.parsear(
                                        "{\"device\":{\"uniqueId\":\"1\"},\"position\":{}}",
                                        json,
                                        AHORA))
                .isInstanceOf(LecturaInvalidaException.class);
        assertThatThrownBy(() -> TraccarForwardParser.parsear("", json, AHORA))
                .isInstanceOf(LecturaInvalidaException.class);
    }
}
