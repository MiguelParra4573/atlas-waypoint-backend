package com.promethea.atlas.waypoint.delivery.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.delivery.domain.DistributionCenter;
import com.promethea.atlas.waypoint.delivery.domain.WorkSchedule;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

class AvisoDeLaTardeServiceTests {

    private final WorkScheduleService horarios = mock();
    private final DistributionCenterStore centros = mock();
    private final Feriados feriados = mock();
    private final WorkdayService jornadas = mock();
    private final WorkdayStore paquetes = mock();
    private final FleetVehicles vehiculos = mock();

    /** Lunes 2027-01-04 a las 10:00 en Quito: en horario de trabajo. */
    private final AvisoDeLaTardeService servicio =
            new AvisoDeLaTardeService(
                    horarios,
                    centros,
                    feriados,
                    jornadas,
                    paquetes,
                    vehiculos,
                    Clock.fixed(Instant.parse("2027-01-04T15:00:00Z"), ZoneOffset.UTC));

    @Test
    void fueraDeHoraNoConsultaJornadasNiFlota() {
        var centro =
                new DistributionCenter(
                        UUID.randomUUID(),
                        "Norte",
                        BigDecimal.ONE,
                        BigDecimal.ONE,
                        null,
                        true,
                        null,
                        null,
                        null,
                        null);
        when(centros.activos()).thenReturn(Flux.just(centro));
        when(horarios.listar()).thenReturn(Flux.just(WorkSchedule.inicial()));
        when(feriados.entre(LocalDate.of(2026, 12, 21), LocalDate.of(2027, 1, 18)))
                .thenReturn(Flux.empty());

        AvisoDeLaTarde aviso = servicio.actual().block();

        assertThat(aviso.notices()).isEmpty();
        assertThat(aviso.unscheduledPackages()).isEmpty();
        verifyNoInteractions(jornadas, paquetes, vehiculos);
    }

    @Test
    void sinCentrosActivosNoHayAviso() {
        when(centros.activos()).thenReturn(Flux.empty());

        AvisoDeLaTarde aviso = servicio.actual().block();

        assertThat(aviso.notices()).isEmpty();
        verifyNoInteractions(horarios, feriados, jornadas, paquetes, vehiculos);
    }
}
