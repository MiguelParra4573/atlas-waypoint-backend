package com.promethea.atlas.waypoint.delivery.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.common.FiltroInvalidoException;
import com.promethea.atlas.waypoint.delivery.domain.PlannedHours;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStatus;
import com.promethea.atlas.waypoint.fleet.application.VehiculoConConductor;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

class WorkdayServiceTests {

    private static final LocalDate LUNES = LocalDate.of(2027, 1, 4);
    private static final OffsetDateTime SALIDA = OffsetDateTime.parse("2027-01-04T09:00-05:00");
    private static final UUID TALLER = new UUID(0, 1);
    private static final UUID CAMION = new UUID(0, 2);

    private final WorkdayStore jornadas = mock();
    private final DistributionCenterStore centros = mock();
    private final FleetVehicles vehiculos = mock();
    private final WorkdayService servicio =
            new WorkdayService(jornadas, centros, vehiculos, mock(PlanificadorDeJornadas.class));

    private static ResumenDeJornada resumen(
            UUID vehiculo,
            LocalDate fecha,
            WorkdayStatus estado,
            int kilos,
            @Nullable OffsetDateTime regreso) {
        return new ResumenDeJornada(
                UUID.randomUUID(),
                0,
                fecha,
                vehiculo,
                UUID.randomUUID(),
                "Norte",
                estado,
                new PlannedHours(SALIDA, SALIDA.plusHours(8), 5, 0),
                1,
                1,
                kilos,
                regreso == null ? null : 1000,
                regreso);
    }

    private List<JornadaEnLista> listar(List<ResumenDeJornada> resumenes) {
        var filtro = new FiltroDeJornadas(LUNES, LUNES.plusDays(30), null, null);
        when(jornadas.listar(filtro)).thenReturn(Flux.fromIterable(resumenes));
        when(vehiculos.conConductor(anyCollection()))
                .thenReturn(
                        Flux.just(
                                new VehiculoConConductor(TALLER, "PBB-1234", 100, false, null),
                                new VehiculoConConductor(CAMION, "PBA-1234", null, true, "Luis")));
        List<JornadaEnLista> lista = servicio.listar(filtro).block();
        verify(jornadas).listar(filtro);
        return lista;
    }

    /** Cada método del puerto es una consulta: no dependen de cuántas jornadas haya. */
    @Test
    void listar60JornadasSonDosConsultas() {
        List<JornadaEnLista> lista =
                listar(
                        IntStream.range(0, 60)
                                .mapToObj(
                                        i ->
                                                resumen(
                                                        i % 2 == 0 ? TALLER : CAMION,
                                                        LUNES.plusDays(29 - i / 2),
                                                        WorkdayStatus.DRAFT,
                                                        1,
                                                        null))
                                .toList());

        assertThat(lista).hasSize(60);
        assertThat(lista)
                .extracting(j -> j.resumen().date() + " " + j.vehiculo().plate())
                .isSorted();
        verify(vehiculos).conConductor(anyCollection());
        verifyNoMoreInteractions(jornadas, vehiculos, centros);
    }

    @Test
    void losProblemasSonLosQueImpidenSalirBien() {
        OffsetDateTime tarde = SALIDA.plusHours(8).plusMinutes(20);

        List<JornadaEnLista> lista =
                listar(
                        List.of(
                                resumen(TALLER, LUNES, WorkdayStatus.DRAFT, 101, null),
                                resumen(
                                        TALLER,
                                        LUNES.plusDays(1),
                                        WorkdayStatus.CONFIRMED,
                                        100,
                                        tarde),
                                resumen(CAMION, LUNES.plusDays(2), WorkdayStatus.DRAFT, 9, SALIDA),
                                resumen(
                                        TALLER,
                                        LUNES.plusDays(3),
                                        WorkdayStatus.CLOSED,
                                        101,
                                        tarde)));

        assertThat(lista)
                .extracting(JornadaEnLista::problemas)
                .containsExactly(
                        List.of(
                                ProblemaDeJornada.VEHICLE_NOT_OPERATIONAL,
                                ProblemaDeJornada.OVER_CAPACITY,
                                ProblemaDeJornada.ROUTE_MISSING),
                        List.of(
                                ProblemaDeJornada.VEHICLE_NOT_OPERATIONAL,
                                ProblemaDeJornada.OVERTIME),
                        List.of(),
                        List.of());
        assertThat(lista.get(1).resumen().overtimeMinutes()).isEqualTo(20);
    }

    @Test
    void elRangoEsDe31DiasComoMucho() {
        assertThat(new FiltroDeJornadas(LUNES, LUNES.plusDays(30), null, null)).isNotNull();
        assertThatThrownBy(() -> new FiltroDeJornadas(LUNES, LUNES.plusDays(31), null, null))
                .isInstanceOf(FiltroInvalidoException.class);
        assertThatThrownBy(() -> new FiltroDeJornadas(LUNES, LUNES.minusDays(1), null, null))
                .isInstanceOf(FiltroInvalidoException.class);
    }
}
