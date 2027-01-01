package com.promethea.atlas.waypoint.simulator.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Un viaje por una recta de varios kilómetros, mirado cada segundo. */
class ConduccionTests {

    private static final Instant INICIO = Instant.parse("2027-01-01T10:00:00Z");
    private static final Duration UN_SEGUNDO = Duration.ofSeconds(1);
    private static final List<PuntoDeRuta> RECTA =
            List.of(new PuntoDeRuta(0, 0), new PuntoDeRuta(0.1, 0));

    private record Momento(Instant hora, double metros, double kmh) {}

    private static List<Momento> viaje(Ruta ruta, int segundos, Conduccion.Maniobra maniobra) {
        Recorrido recorrido = new Recorrido(ruta);
        Conduccion conduccion =
                new Conduccion(recorrido, new Semaforos(ruta, recorrido.largoDelCircuito()), 117);
        List<Momento> momentos = new ArrayList<>();
        for (int i = 1; i <= segundos; i++) {
            Instant hora = INICIO.plusSeconds(i);
            conduccion.avanzar(hora, UN_SEGUNDO, maniobra);
            momentos.add(new Momento(hora, recorrido.metros(), conduccion.velocidadKmh()));
        }
        return momentos;
    }

    @Test
    void sinSemaforosLlegaAVelocidadDeCiudadYSeMantiene() {
        List<Momento> viaje = viaje(new Ruta("a", RECTA), 200, Conduccion.Maniobra.NORMAL);

        assertThat(viaje.get(0).kmh()).isBetween(1.0, 10.0);
        assertThat(viaje.subList(10, 200))
                .allSatisfy(
                        m ->
                                assertThat(m.kmh())
                                        .isBetween(
                                                (double) Conduccion.CIUDAD_MINIMA_KMH,
                                                (double) Conduccion.CIUDAD_MAXIMA_KMH));
        assertThat(viaje.subList(10, 200).stream().map(Momento::kmh).distinct().count())
                .isGreaterThan(3);
    }

    @Test
    void frenaAntesDelSemaforoEnRojoYArrancaEnVerde() {
        Ruta ruta = new Ruta("a", RECTA, List.of(300.0, 700.0, 1100.0, 1500.0, 1900.0, 2300.0));
        double largo = new Recorrido(ruta).largoDelCircuito();
        Semaforos semaforos = new Semaforos(ruta, largo);

        List<Momento> viaje = viaje(ruta, 400, Conduccion.Maniobra.NORMAL);

        List<Momento> detenido = viaje.stream().filter(m -> m.kmh() == 0).toList();
        assertThat(detenido).isNotEmpty();
        assertThat(detenido)
                .allSatisfy(
                        m -> {
                            Semaforo siguiente = semaforos.siguiente(m.metros());
                            assertThat(siguiente).isNotNull();
                            assertThat(semaforos.distancia(m.metros(), siguiente))
                                    .isBetween(0.0, 2.0);
                            // Un paso antes todavía era rojo: no se queda parado en verde.
                            assertThat(siguiente.enRojo(m.hora().minus(Conduccion.PASO))).isTrue();
                        });
        assertThat(viaje.get(399).metros()).isGreaterThan(2300);
    }

    @Test
    void laVelocidadNuncaSalta() {
        Ruta ruta = new Ruta("a", RECTA, List.of(300.0, 700.0, 1100.0, 1500.0));

        List<Momento> viaje = viaje(ruta, 300, Conduccion.Maniobra.NORMAL);

        for (int i = 1; i < viaje.size(); i++) {
            double cambio = (viaje.get(i).kmh() - viaje.get(i - 1).kmh()) / 3.6;
            assertThat(cambio)
                    .isBetween(-Conduccion.FRENADO_MAXIMO - 1e-6, Conduccion.ACELERACION + 1e-6);
        }
    }

    @Test
    void enExcesoNoParaEnLosSemaforos() {
        Ruta ruta = new Ruta("a", RECTA, List.of(300.0, 500.0, 700.0, 900.0, 1100.0));

        List<Momento> viaje = viaje(ruta, 40, Conduccion.Maniobra.EXCESO);

        assertThat(viaje.stream().map(Momento::kmh).toList()).isSorted();
        assertThat(viaje.get(39).kmh()).isCloseTo(117, within(0.01));
    }

    @Test
    void elRojoDuraMuchoMenosQueUnaParadaProlongada() {
        Semaforo semaforo = new Semaforo(100, Duration.ofSeconds(7));

        long enRojo = 0;
        for (int i = 0; i < 60; i++) {
            enRojo += semaforo.enRojo(INICIO.plusSeconds(i)) ? 1 : 0;
        }

        assertThat(enRojo).isEqualTo(Semaforo.ROJO.toSeconds());
        assertThat(Semaforo.ROJO).isLessThanOrEqualTo(Duration.ofSeconds(40));
    }

    @Test
    void enUnaRutaAbiertaElSemaforoEstaDeIdaYDeVuelta() {
        Ruta ruta = new Ruta("a", RECTA, List.of(300.0));
        Semaforos semaforos = new Semaforos(ruta, 2000);

        assertThat(semaforos.siguiente(0).metros()).isEqualTo(300);
        assertThat(semaforos.siguiente(300).metros()).isEqualTo(1700);
        assertThat(semaforos.siguiente(1800).metros()).isEqualTo(300);
        assertThat(semaforos.distancia(1800, semaforos.siguiente(1800))).isEqualTo(500);
    }
}
