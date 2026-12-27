package com.promethea.atlas.waypoint.alert.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.domain.ClaseDeFeriado;
import com.promethea.atlas.waypoint.alert.domain.Feriado;
import com.promethea.atlas.waypoint.alert.domain.FeriadoDuplicadoException;
import com.promethea.atlas.waypoint.alert.domain.FeriadoInvalidoException;
import com.promethea.atlas.waypoint.alert.domain.FeriadoNoEncontradoException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class CalendarioDeFeriadosTests {

    private final FeriadoStore store = mock(FeriadoStore.class);

    /** En UTC ya es 2028; en Guayaquil todavía es 31 de diciembre de 2027. */
    private final CalendarioDeFeriados calendario =
            new CalendarioDeFeriados(
                    store, Clock.fixed(Instant.parse("2028-01-01T03:00:00Z"), ZoneOffset.UTC));

    private static final LocalDate NAVIDAD = LocalDate.of(2027, 12, 25);

    private static Feriado navidad() {
        return Feriado.nuevo(NAVIDAD, "Navidad", ClaseDeFeriado.FERIADO);
    }

    @Test
    void sinAnioUsaElDeEcuador() {
        when(store.entre(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31)))
                .thenReturn(Flux.just(navidad()));

        StepVerifier.create(calendario.delAnio(null)).expectNextCount(1).verifyComplete();
    }

    @Test
    void unAnioFueraDeRangoONoNumericoFalla() {
        for (String anio : new String[] {"1999", "2101", "abc", ""}) {
            StepVerifier.create(calendario.delAnio(anio))
                    .verifyError(FeriadoInvalidoException.class);
        }
    }

    @Test
    void unDiaCorrienteNoDevuelveNada() {
        when(store.buscarPorFecha(NAVIDAD.plusDays(1))).thenReturn(Mono.empty());

        StepVerifier.create(calendario.delDia(NAVIDAD.plusDays(1))).verifyComplete();
    }

    @Test
    void elDiaSeRecuerdaHastaQueAlgoCambia() {
        when(store.buscarPorFecha(NAVIDAD)).thenReturn(Mono.just(navidad()));
        calendario.delDia(NAVIDAD).block();
        calendario.delDia(NAVIDAD).block();
        verify(store, times(1)).buscarPorFecha(NAVIDAD);

        UUID id = UUID.randomUUID();
        when(store.buscarPorId(id)).thenReturn(Mono.just(navidad()));
        when(store.borrar(id)).thenReturn(Mono.empty());
        calendario.borrar(id).block();
        when(store.buscarPorFecha(NAVIDAD)).thenReturn(Mono.empty());

        StepVerifier.create(calendario.delDia(NAVIDAD)).verifyComplete();
    }

    @Test
    void conLaBaseCaidaValeLoLeidoYSinLecturaPreviaElFalloSale() {
        var ahora = new AtomicReference<>(Instant.parse("2027-12-25T12:00:00Z"));
        Clock reloj = mock(Clock.class);
        when(reloj.instant()).thenAnswer(inv -> ahora.get());
        var conReloj = new CalendarioDeFeriados(store, reloj);
        when(store.buscarPorFecha(NAVIDAD)).thenReturn(Mono.just(navidad()));
        conReloj.delDia(NAVIDAD).block();

        ahora.set(ahora.get().plusSeconds(60));
        when(store.buscarPorFecha(any())).thenReturn(Mono.error(new IllegalStateException("base")));

        StepVerifier.create(conReloj.delDia(NAVIDAD)).expectNextCount(1).verifyComplete();
        StepVerifier.create(conReloj.delDia(NAVIDAD.plusDays(1)))
                .verifyError(IllegalStateException.class);
    }

    @Test
    void altaEnFechaOcupadaNoGuarda() {
        when(store.buscarPorFecha(NAVIDAD)).thenReturn(Mono.just(navidad()));

        StepVerifier.create(
                        calendario.crear(new CambioDeFeriado("2027-12-25", "Otra", "SUSPENSION")))
                .verifyError(FeriadoDuplicadoException.class);
        verify(store, never()).guardar(any());
    }

    @Test
    void fechaInexistenteOClaseDesconocidaFallan() {
        StepVerifier.create(calendario.crear(new CambioDeFeriado("2027-02-29", "X", "FERIADO")))
                .verifyError(FeriadoInvalidoException.class);
        StepVerifier.create(calendario.crear(new CambioDeFeriado("2027-03-01", "X", "OTRA")))
                .verifyError(FeriadoInvalidoException.class);
    }

    @Test
    void borrarUnoInexistenteFalla() {
        UUID id = UUID.randomUUID();
        when(store.buscarPorId(id)).thenReturn(Mono.empty());

        StepVerifier.create(calendario.borrar(id)).verifyError(FeriadoNoEncontradoException.class);
    }
}
