package com.promethea.atlas.waypoint.telemetry.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CortesDeSenalTests {

    private static final UUID VEHICULO = UUID.randomUUID();
    private static final OffsetDateTime T0 = OffsetDateTime.parse("2026-12-15T10:00:00Z");

    private static Position punto(long segundos) {
        return Position.deTelemetria(
                VEHICULO,
                T0.plusSeconds(segundos),
                BigDecimal.valueOf(4.0 + segundos * 0.000001),
                BigDecimal.valueOf(-74.0),
                null,
                null);
    }

    private static List<Position> enSegundos(long... segundos) {
        return Arrays.stream(segundos).mapToObj(CortesDeSenalTests::punto).toList();
    }

    @Test
    void sinPuntosNiCortesNiTramos() {
        assertThat(CortesDeSenal.de(List.of())).isEmpty();
        assertThat(CortesDeSenal.tramos(List.of())).isEmpty();
    }

    @Test
    void unPuntoEsUnTramoSinCortes() {
        List<Position> puntos = enSegundos(0);

        assertThat(CortesDeSenal.de(puntos)).isEmpty();
        assertThat(CortesDeSenal.tramos(puntos)).containsExactly(puntos);
    }

    @Test
    void lecturasSeguidasNoTienenCortes() {
        List<Position> puntos = enSegundos(0, 60, 120);

        assertThat(CortesDeSenal.de(puntos)).isEmpty();
        assertThat(CortesDeSenal.tramos(puntos)).containsExactly(puntos);
    }

    @Test
    void justoEnElUmbralNoEsCorte() {
        assertThat(CortesDeSenal.de(enSegundos(0, 120))).isEmpty();
    }

    @Test
    void unSegundoMasDelUmbralEsCorte() {
        assertThat(CortesDeSenal.de(enSegundos(0, 121)))
                .containsExactly(new CorteDeSenal(T0, T0.plusSeconds(121)));
    }

    @Test
    void variosCortesPartenElRecorrido() {
        List<Position> puntos = enSegundos(0, 10, 300, 310, 900);

        assertThat(CortesDeSenal.de(puntos))
                .containsExactly(
                        new CorteDeSenal(T0.plusSeconds(10), T0.plusSeconds(300)),
                        new CorteDeSenal(T0.plusSeconds(310), T0.plusSeconds(900)));
        assertThat(CortesDeSenal.tramos(puntos))
                .containsExactly(puntos.subList(0, 2), puntos.subList(2, 4), puntos.subList(4, 5));
    }

    @Test
    void laReduccionConservaLosBordesDeCadaCorte() {
        List<Position> puntos = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            puntos.add(punto(i));
        }
        for (int i = 0; i < 30; i++) {
            puntos.add(punto(1000 + i));
        }

        assertThat(SimplificadorDeRecorrido.reducir(puntos, 10, 5))
                .containsExactly(puntos.get(0), puntos.get(29), puntos.get(30), puntos.get(59));
    }

    @Test
    void losBordesPesanMasQueElTope() {
        List<Position> puntos = enSegundos(0, 1, 2, 500, 501, 502);

        assertThat(SimplificadorDeRecorrido.reducir(puntos, 2, 5))
                .containsExactly(puntos.get(0), puntos.get(2), puntos.get(3), puntos.get(5));
    }
}
