package com.promethea.atlas.waypoint.telemetry.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GuiaDeConexionTests {

    private static final Map<String, GpsProperties.Marca> MARCAS =
            Map.of(
                    "teltonika", new GpsProperties.Marca("Teltonika", "teltonika", 5027),
                    "concox", new GpsProperties.Marca("Concox / Jimi", "gt06", 5023));

    private static GuiaDeConexion.Guia guia(String host, String secreto, String... abiertas) {
        return new GuiaDeConexion(
                        new GpsProperties(
                                "https://flota.ejemplo.com/", host, MARCAS, List.of(abiertas)),
                        new IngestaHttpProperties(secreto, 200, 120, Duration.ofMinutes(5)))
                .actual();
    }

    @Test
    void conHostYSecretoLaPasarelaQuedaHabilitadaConSoloLasMarcasAbiertas() {
        var guia = guia("gps.ejemplo.com", "secreto", "concox");

        assertThat(guia.habilitada()).isTrue();
        assertThat(guia.gatewayHost()).isEqualTo("gps.ejemplo.com");
        assertThat(guia.phoneUrlBase()).isEqualTo("https://flota.ejemplo.com");
        assertThat(guia.marcas())
                .containsExactly(
                        new GuiaDeConexion.MarcaAbierta("concox", "Concox / Jimi", "gt06", 5023));
    }

    @Test
    void sinHostOSinSecretoQuedaDeshabilitada() {
        assertThat(guia("", "secreto", "teltonika").habilitada()).isFalse();
        assertThat(guia(" ", "secreto", "teltonika").habilitada()).isFalse();
        assertThat(guia("gps.ejemplo.com", "", "teltonika").habilitada()).isFalse();
    }

    @Test
    void unaMarcaAbiertaSinDefinirNoDejaArrancar() {
        assertThatNullPointerException()
                .isThrownBy(() -> guia("h", "s", "otra"))
                .withMessageContaining("otra");
    }
}
