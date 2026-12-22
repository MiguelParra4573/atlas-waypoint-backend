package com.promethea.atlas.waypoint.kpi.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Prueba unitaria de la distancia: haversine y descarte de saltos de GPS. */
class DistanciaRecorridaTests {

    private static final OffsetDateTime T0 = OffsetDateTime.parse("2026-12-22T10:00:00Z");
    private static final UUID V = UUID.randomUUID();

    private static MuestraDePosicion m(UUID v, int minutos, double lat, double lon) {
        return new MuestraDePosicion(v, T0.plusMinutes(minutos), lat, lon, null);
    }

    @Test
    void tramoQuitoNorteSurEstaDentroDelUnoPorCiento() {
        // Mitad del Mundo a Quitumbe. Esperado aparte, con aproximación plana: 0,2877 grados de
        // latitud = 31,99 km, 0,0942 de longitud = 10,48 km, hipotenusa 33,66 km.
        double esperado = 33.66;
        List<MuestraDePosicion> muestras =
                List.of(m(V, 0, -0.0023, -78.4558), m(V, 60, -0.2900, -78.5500));

        double km = DistanciaRecorrida.km(muestras, 200);

        assertThat(km).isCloseTo(esperado, within(esperado * 0.01));
    }

    @Test
    void ordenaPorTiempoYNoUneVehiculos() {
        UUID otro = UUID.randomUUID();
        List<MuestraDePosicion> desordenadas =
                List.of(m(V, 60, 0.0, 1.0), m(otro, 30, 50.0, 50.0), m(V, 0, 0.0, 0.0));

        double km = DistanciaRecorrida.km(desordenadas, 200);

        assertThat(km).isCloseTo(111.2, within(1.2));
    }

    @Test
    void unSaltoImposibleSeDescarta() {
        // 1 grado de longitud (~111 km) en un minuto: 6.670 km/h.
        List<MuestraDePosicion> muestras = List.of(m(V, 0, 0.0, 0.0), m(V, 1, 0.0, 1.0));

        assertThat(DistanciaRecorrida.km(muestras, 200)).isZero();
    }

    @Test
    void intervaloCeroONegativoSeDescarta() {
        List<MuestraDePosicion> muestras = List.of(m(V, 5, 0.0, 0.0), m(V, 5, 0.0, 0.001));

        assertThat(DistanciaRecorrida.km(muestras, 200)).isZero();
    }

    @Test
    void sinMuestrasONunaSolaDaCero() {
        assertThat(DistanciaRecorrida.km(List.of(), 200)).isZero();
        assertThat(DistanciaRecorrida.km(List.of(m(V, 0, 0.0, 0.0)), 200)).isZero();
    }
}
