package com.promethea.atlas.waypoint.telemetry.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SimplificadorDeRecorridoTests {

    private static final UUID VEHICULO = UUID.randomUUID();
    private static final OffsetDateTime T0 = OffsetDateTime.parse("2026-12-15T10:00:00Z");

    private static Position punto(int i, double lat, double lon) {
        return Position.deTelemetria(
                VEHICULO,
                T0.plusSeconds(i),
                BigDecimal.valueOf(lat),
                BigDecimal.valueOf(lon),
                null,
                null);
    }

    @Test
    void siCabenNoTocaNada() {
        List<Position> puntos = List.of(punto(0, 4.0, -74.0), punto(1, 4.001, -74.0));

        assertThat(SimplificadorDeRecorrido.reducir(puntos, 2, 5)).isSameAs(puntos);
    }

    @Test
    void unaRectaQuedaEnPrimeroYUltimo() {
        List<Position> puntos = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            puntos.add(punto(i, 4.0 + i * 0.0001, -74.0));
        }

        List<Position> reducidos = SimplificadorDeRecorrido.reducir(puntos, 10, 5);

        assertThat(reducidos).containsExactly(puntos.getFirst(), puntos.getLast());
    }

    @Test
    void conservaLaEsquinaDeUnaL() {
        List<Position> puntos = new ArrayList<>();
        for (int i = 0; i <= 50; i++) {
            puntos.add(punto(i, 4.0 + i * 0.0001, -74.0));
        }
        for (int i = 1; i <= 50; i++) {
            puntos.add(punto(50 + i, 4.005, -74.0 + i * 0.0001));
        }

        List<Position> reducidos = SimplificadorDeRecorrido.reducir(puntos, 10, 5);

        assertThat(reducidos).hasSize(3);
        assertThat(reducidos.get(1)).isEqualTo(puntos.get(50));
        assertThat(reducidos.getFirst()).isEqualTo(puntos.getFirst());
        assertThat(reducidos.getLast()).isEqualTo(puntos.getLast());
    }

    @Test
    void siLaToleranciaNoBastaLaDuplicaHastaCumplirElTope() {
        List<Position> puntos = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            puntos.add(punto(i, 4.0 + i * 0.0001, -74.0 + Math.sin(i / 7.0) * 0.001));
        }

        List<Position> reducidos = SimplificadorDeRecorrido.reducir(puntos, 50, 0.5);

        assertThat(reducidos).hasSizeLessThanOrEqualTo(50).hasSizeGreaterThan(2);
        assertThat(reducidos.getFirst()).isEqualTo(puntos.getFirst());
        assertThat(reducidos.getLast()).isEqualTo(puntos.getLast());
        assertThat(reducidos).isSortedAccordingTo((a, b) -> a.ts().compareTo(b.ts()));
    }

    @Test
    void aguantaMuchosPuntosSinDesbordarLaPila() {
        List<Position> puntos = new ArrayList<>();
        for (int i = 0; i < 50_000; i++) {
            puntos.add(punto(i, 4.0 + i * 1e-6, -74.0 + (i % 2) * 1e-5));
        }

        assertThat(SimplificadorDeRecorrido.reducir(puntos, 2000, 5))
                .hasSizeLessThanOrEqualTo(2000);
    }

    @Test
    void rechazaUnTopeMenorADos() {
        assertThatThrownBy(() -> SimplificadorDeRecorrido.reducir(List.of(), 1, 5))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
