package com.promethea.atlas.waypoint.simulator.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.promethea.atlas.waypoint.simulator.domain.ConfiguracionDeRuido;
import com.promethea.atlas.waypoint.simulator.domain.Lectura;
import com.promethea.atlas.waypoint.simulator.domain.PuntoDeRuta;
import com.promethea.atlas.waypoint.simulator.domain.Ruta;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** La corrida con una fuente y un publicador escritos a mano, y con intervalos en milisegundos. */
class SimulacionTests {

    private static final Ruta RUTA =
            new Ruta("norte", List.of(new PuntoDeRuta(0, 0), new PuntoDeRuta(1, 0)));
    private static final List<VehiculoEnRuta> TRES =
            List.of(
                    new VehiculoEnRuta(UUID.randomUUID(), RUTA),
                    new VehiculoEnRuta(UUID.randomUUID(), RUTA),
                    new VehiculoEnRuta(UUID.randomUUID(), RUTA));

    /** Guarda cada lectura en orden de llegada; varios hilos publican a la vez. */
    private final ConcurrentLinkedQueue<Lectura> publicadas = new ConcurrentLinkedQueue<>();

    private final PublicadorDeTelemetria publicador = publicadas::add;

    @Test
    void sinVehiculosFalla() {
        Simulacion simulacion = new Simulacion(cuantos -> List.of(), publicador, Clock.systemUTC());

        assertThatThrownBy(() -> simulacion.correr(parametros(Duration.ofMillis(200))))
                .isInstanceOf(IllegalStateException.class);
        assertThat(publicadas).isEmpty();
    }

    @Test
    void reporteCuadraConLoPublicado() {
        Reporte reporte = conTres().correr(parametros(Duration.ofSeconds(2)));

        assertThat(reporte.publicados()).isEqualTo(publicadas.size()).isPositive();
        Map<UUID, List<Lectura>> porVehiculo = porVehiculo();
        long duplicados =
                porVehiculo.values().stream()
                        .mapToLong(
                                lecturas -> lecturas.size() - lecturas.stream().distinct().count())
                        .sum();
        assertThat(reporte.duplicados()).isEqualTo(duplicados);
        assertThat(reporte.desordenados()).isEqualTo(desordenadas(porVehiculo.values()));
        assertThat(reporte.episodios().values().stream().mapToLong(Long::longValue).sum())
                .isPositive();
    }

    @Test
    void cadaVehiculoPublicaDentroDelIntervalo() {
        conTres().correr(parametros(Duration.ofSeconds(1)));

        for (List<Lectura> lecturas : porVehiculo().values()) {
            List<Lectura> ordenadas =
                    lecturas.stream()
                            .distinct()
                            .sorted((a, b) -> a.ts().compareTo(b.ts()))
                            .toList();
            assertThat(ordenadas).hasSizeGreaterThan(5);
            for (int i = 1; i < ordenadas.size(); i++) {
                Duration entre = Duration.between(ordenadas.get(i - 1).ts(), ordenadas.get(i).ts());
                assertThat(entre).isBetween(Duration.ofMillis(10), Duration.ofMillis(200));
            }
        }
    }

    @Test
    void laCorridaTerminaAlCumplirseLaDuracion() {
        long inicio = System.nanoTime();

        conTres().correr(parametros(Duration.ofSeconds(2)));

        assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofSeconds(3));
    }

    @Test
    void losQueCompartenRutaSalenRepartidos() {
        Ruta otra = new Ruta("sur", List.of(new PuntoDeRuta(0, 0), new PuntoDeRuta(-1, 0)));
        List<VehiculoEnRuta> flota = new ArrayList<>(TRES);
        flota.add(1, new VehiculoEnRuta(UUID.randomUUID(), otra));

        assertThat(Simulacion.salidas(flota)).containsExactly(0, 0, 1.0 / 3, 2.0 / 3);
    }

    private Simulacion conTres() {
        return new Simulacion(cuantos -> TRES, publicador, Clock.systemUTC());
    }

    private static ParametrosDeCorrida parametros(Duration duracion) {
        return new ParametrosDeCorrida(
                3,
                42,
                duracion,
                Duration.ofMillis(10),
                Duration.ofMillis(30),
                new ConfiguracionDeRuido(0.1, 0.1, 0.1, 0.1, 90, 3, 3));
    }

    private Map<UUID, List<Lectura>> porVehiculo() {
        return publicadas.stream()
                .collect(
                        Collectors.groupingBy(
                                Lectura::vehicleId, Collectors.toCollection(ArrayList::new)));
    }

    /** Cuántas lecturas llegaron después de otra más nueva del mismo vehículo. */
    private static long desordenadas(Collection<List<Lectura>> porVehiculo) {
        long total = 0;
        for (List<Lectura> lecturas : porVehiculo) {
            for (int i = 1; i < lecturas.size(); i++) {
                if (lecturas.get(i).ts().isBefore(lecturas.get(i - 1).ts())) {
                    total++;
                }
            }
        }
        return total;
    }
}
