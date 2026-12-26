package com.promethea.atlas.waypoint.telemetry.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class LecturaDeDispositivoTests {

    private static final Instant AHORA = Instant.parse("2026-12-20T10:00:00Z");
    private static final Duration FUTURO = Duration.ofMinutes(5);

    private static LecturaDeDispositivo lectura(
            Instant ts, double lat, double lon, Double precision) {
        return LecturaDeDispositivo.de(ts, lat, lon, 10d, 90d, precision);
    }

    @Test
    void losNudosSePasanAKmh() {
        assertThat(LecturaDeDispositivo.nudosAKmh(10)).isEqualTo(18.52);
    }

    @Test
    void losMetrosPorSegundoSePasanAKmh() {
        assertThat(LecturaDeDispositivo.metrosPorSegundoAKmh(10)).isEqualTo(36.0);
    }

    @Test
    void elRumboQuedaEnCeroATrescientosSesenta() {
        assertThat(LecturaDeDispositivo.normalizarRumbo(0)).isZero();
        assertThat(LecturaDeDispositivo.normalizarRumbo(360)).isZero();
        assertThat(LecturaDeDispositivo.normalizarRumbo(450)).isEqualTo(90);
        assertThat(LecturaDeDispositivo.normalizarRumbo(-90)).isEqualTo(270);
        assertThat(LecturaDeDispositivo.normalizarRumbo(-1e-20)).isLessThan(360);
    }

    @Test
    void sinVelocidadNiRumboElContratoRecibeCero() {
        LecturaDeDispositivo l = LecturaDeDispositivo.de(AHORA, 1, 2, null, null, null);

        assertThat(l.speedKmh()).isZero();
        assertThat(l.headingDeg()).isZero();
    }

    @Test
    void unaVelocidadNegativaDeAndroidSeTomaComoCero() {
        assertThat(LecturaDeDispositivo.de(AHORA, 1, 2, -1d, 10d, null).speedKmh()).isZero();
    }

    @Test
    void unaLecturaNormalPasaLaValidacion() {
        assertThatCode(() -> lectura(AHORA, -12.05, -77.04, 15d).validar(AHORA, FUTURO, 200))
                .doesNotThrowAnyException();
    }

    @Test
    void sinPrecisionNoSeExigeNinguna() {
        assertThatCode(() -> lectura(AHORA, 0, 0, null).validar(AHORA, FUTURO, 200))
                .doesNotThrowAnyException();
    }

    @Test
    void latitudOLongitudFueraDeRangoSeDescartan() {
        assertThatThrownBy(() -> lectura(AHORA, 90.1, 0, null).validar(AHORA, FUTURO, 200))
                .isInstanceOf(LecturaInvalidaException.class);
        assertThatThrownBy(() -> lectura(AHORA, 0, -180.5, null).validar(AHORA, FUTURO, 200))
                .isInstanceOf(LecturaInvalidaException.class);
        assertThatThrownBy(() -> lectura(AHORA, Double.NaN, 0, null).validar(AHORA, FUTURO, 200))
                .isInstanceOf(LecturaInvalidaException.class);
    }

    @Test
    void unaHoraAMasDeCincoMinutosEnElFuturoSeDescarta() {
        assertThatCode(() -> lectura(AHORA.plus(FUTURO), 0, 0, null).validar(AHORA, FUTURO, 200))
                .doesNotThrowAnyException();
        assertThatThrownBy(
                        () ->
                                lectura(AHORA.plus(FUTURO).plusSeconds(1), 0, 0, null)
                                        .validar(AHORA, FUTURO, 200))
                .isInstanceOf(LecturaInvalidaException.class)
                .hasMessageContaining("futuro");
    }

    @Test
    void unaPrecisionPeorQueElMaximoSeDescarta() {
        assertThatCode(() -> lectura(AHORA, 0, 0, 200d).validar(AHORA, FUTURO, 200))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> lectura(AHORA, 0, 0, 200.1).validar(AHORA, FUTURO, 200))
                .isInstanceOf(LecturaInvalidaException.class)
                .hasMessageContaining("precisión");
    }
}
