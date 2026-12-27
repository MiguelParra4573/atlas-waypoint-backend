package com.promethea.atlas.waypoint.alert.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.CalendarioPicoYPlaca;
import com.promethea.atlas.waypoint.alert.domain.ConfiguracionPicoYPlaca;
import com.promethea.atlas.waypoint.alert.domain.Feriado;
import com.promethea.atlas.waypoint.alert.domain.FranjaHoraria;
import com.promethea.atlas.waypoint.alert.infrastructure.persistence.TiposDeVehiculoAdapter;
import com.promethea.atlas.waypoint.fleet.application.ConsultaDeTiposDeVehiculo;
import com.promethea.atlas.waypoint.fleet.application.ConsultaDeVehiculos;
import com.promethea.atlas.waypoint.fleet.application.VehiculoDeFlota;
import com.promethea.atlas.waypoint.fleet.domain.ExencionPicoPlaca;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.jspecify.annotations.Nullable;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * El pico y placa armado con las clases reales y los bordes (base y flota) en memoria, con reloj
 * movible. Por defecto: regla encendida, con zona, valores sembrados, y el vehículo {@link #id} es
 * una furgoneta PBA1231 (le toca los lunes) que está dentro de la zona.
 */
final class PicoYPlacaDePrueba {

    static final UUID ZONA = UUID.randomUUID();

    final UUID id = UUID.randomUUID();
    final AtomicReference<Instant> ahora =
            new AtomicReference<>(Instant.parse("2026-12-14T12:00:00Z"));
    final PicoYPlacaStore store = mock(PicoYPlacaStore.class);
    final FeriadoStore feriadoStore = mock(FeriadoStore.class);
    final ConsultaDeVehiculos flota = mock(ConsultaDeVehiculos.class);
    final ZonaDeRestriccion zona = mock(ZonaDeRestriccion.class);
    final Clock reloj = mock(Clock.class);

    final CalendarioDeFeriados feriados;
    final TiposDeVehiculoAdapter vehiculos;
    final ConfiguracionDePicoYPlaca configuracion;
    final RestriccionPicoYPlaca restriccion;
    final PicoYPlacaRule regla;

    PicoYPlacaDePrueba() {
        when(reloj.instant()).thenAnswer(inv -> ahora.get());
        when(feriadoStore.buscarPorFecha(any())).thenReturn(Mono.empty());
        when(zona.activa(ZONA)).thenReturn(Mono.just(true));
        estaDentro(true);
        configurada(config(true, ZONA, List.of()));
        vehiculo("PBA1231", "VAN", true, null);
        feriados = new CalendarioDeFeriados(feriadoStore, reloj, mock(TransactionalOperator.class));
        vehiculos = new TiposDeVehiculoAdapter(flota, mock(ConsultaDeTiposDeVehiculo.class), reloj);
        configuracion =
                new ConfiguracionDePicoYPlaca(store, zona, vehiculos, ReglasDePrueba.con(), reloj);
        restriccion = new RestriccionPicoYPlaca(feriados, vehiculos);
        regla = new PicoYPlacaRule(configuracion, restriccion, zona, reloj);
    }

    static ConfiguracionPicoYPlaca config(
            boolean activa, @Nullable UUID geocerca, List<String> excluidos) {
        return new ConfiguracionPicoYPlaca(
                activa,
                AlertSeverity.MEDIUM,
                geocerca,
                new CalendarioPicoYPlaca(
                        List.of(franja("06:00", "09:30"), franja("16:00", "20:00")),
                        Map.of(
                                DayOfWeek.MONDAY, Set.of(1, 2),
                                DayOfWeek.TUESDAY, Set.of(3, 4),
                                DayOfWeek.WEDNESDAY, Set.of(5, 6),
                                DayOfWeek.THURSDAY, Set.of(7, 8),
                                DayOfWeek.FRIDAY, Set.of(9, 0))),
                excluidos,
                null,
                null);
    }

    private static FranjaHoraria franja(String inicio, String fin) {
        return new FranjaHoraria(LocalTime.parse(inicio), LocalTime.parse(fin));
    }

    void configurada(ConfiguracionPicoYPlaca nueva) {
        when(store.leer()).thenReturn(Mono.just(nueva));
    }

    void vehiculo(
            String placa, String tipo, boolean operativo, @Nullable ExencionPicoPlaca exencion) {
        var vehiculo = new VehiculoDeFlota(id, placa, tipo, operativo, exencion);
        when(flota.porId(id)).thenReturn(Mono.just(vehiculo));
        when(flota.operativos()).thenReturn(Flux.just(vehiculo));
    }

    void estaDentro(boolean dentro) {
        when(zona.zonaQueContiene(any(), any()))
                .thenReturn(dentro ? Mono.just("Centro") : Mono.empty());
    }

    void esFeriado(Feriado feriado) {
        when(feriadoStore.buscarPorFecha(feriado.fecha())).thenReturn(Mono.just(feriado));
    }

    void sinBase() {
        var caida = new IllegalStateException("base");
        when(store.leer()).thenReturn(Mono.error(caida));
        when(feriadoStore.buscarPorFecha(any(LocalDate.class))).thenReturn(Mono.error(caida));
        when(flota.porId(id)).thenReturn(Mono.error(caida));
        when(zona.zonaQueContiene(any(), any())).thenReturn(Mono.error(caida));
        when(zona.activa(any())).thenReturn(Mono.error(caida));
    }

    /** Pasa el tiempo suficiente para que venzan todas las cachés. */
    void vencenLasCaches() {
        ahora.set(ahora.get().plusSeconds(60));
    }
}
