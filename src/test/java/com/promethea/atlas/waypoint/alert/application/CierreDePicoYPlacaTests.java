package com.promethea.atlas.waypoint.alert.application;

import static com.promethea.atlas.waypoint.alert.application.PicoYPlacaDePrueba.ZONA;
import static com.promethea.atlas.waypoint.alert.application.PicoYPlacaDePrueba.config;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.ClaseDeFeriado;
import com.promethea.atlas.waypoint.alert.domain.Feriado;
import com.promethea.atlas.waypoint.fleet.domain.ExencionPicoPlaca;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** El barrido, con una alerta abierta. La hora de partida es el lunes a las 07:00 de Ecuador. */
class CierreDePicoYPlacaTests {

    private final PicoYPlacaDePrueba mundo = new PicoYPlacaDePrueba();
    private final AlertStore alertas = mock(AlertStore.class);
    private final AlertService servicio = mock(AlertService.class);
    private final CierreDePicoYPlaca cierre =
            new CierreDePicoYPlaca(
                    alertas,
                    servicio,
                    mundo.configuracion,
                    mundo.restriccion,
                    mundo.zona,
                    mundo.reloj);

    @BeforeEach
    void preparar() {
        when(alertas.abiertasDeTipo(AlertType.PICO_Y_PLACA))
                .thenReturn(
                        Flux.just(
                                Alert.nueva(
                                        mundo.id, AlertType.PICO_Y_PLACA, AlertSeverity.MEDIUM)));
        when(servicio.resolverAbierta(mundo.id, AlertType.PICO_Y_PLACA)).thenReturn(Mono.empty());
    }

    private void barrer() {
        StepVerifier.create(cierre.barrer()).verifyComplete();
    }

    private void cierra() {
        barrer();
        verify(servicio).resolverAbierta(mundo.id, AlertType.PICO_Y_PLACA);
    }

    private void noCierra() {
        barrer();
        verify(servicio, never()).resolverAbierta(any(), any());
    }

    private void sonLas(String instante) {
        mundo.ahora.set(Instant.parse(instante));
    }

    @Test
    void dentroDeLaFranjaNoCierraAunqueNoHayaPosiciones() {
        sonLas("2026-12-14T14:29:59Z");

        noCierra();
    }

    @Test
    void alTerminarLaFranjaCierra() {
        sonLas("2026-12-14T14:30:00Z");

        cierra();
    }

    @Test
    void elFeriadoCierra() {
        mundo.esFeriado(
                Feriado.nuevo(LocalDate.of(2026, 12, 14), "Prueba", ClaseDeFeriado.SUSPENSION));

        cierra();
    }

    @Test
    void laExencionCierra() {
        mundo.vehiculo("PBA1231", "VAN", true, new ExencionPicoPlaca("Salud", null));

        cierra();
    }

    @Test
    void elTipoExcluidoCierra() {
        mundo.configurada(config(true, ZONA, List.of("VAN")));

        cierra();
    }

    @Test
    void elDigitoCambiadoCierra() {
        mundo.vehiculo("PBA1239", "VAN", true, null);

        cierra();
    }

    @Test
    void elVehiculoDadoDeBajaCierra() {
        mundo.vehiculo("PBA1231", "VAN", false, null);

        cierra();
    }

    @Test
    void elVehiculoBorradoCierra() {
        when(mundo.flota.porId(mundo.id)).thenReturn(Mono.empty());

        cierra();
    }

    @Test
    void sinZonaElegidaCierra() {
        mundo.configurada(config(false, null, List.of()));

        cierra();
    }

    @Test
    void laZonaDesactivadaCierra() {
        when(mundo.zona.activa(ZONA)).thenReturn(Mono.just(false));

        cierra();
    }

    @Test
    void apagadaNoCierraMientrasDureLaFranja() {
        mundo.configurada(config(false, ZONA, List.of()));

        noCierra();
    }

    @Test
    void sinDatosNoCierraNiFalla() {
        mundo.sinBase();

        noCierra();
    }

    /**
     * Un teléfono descarga a las 11:00 una posición de las 07:00: la regla abre la alerta (decide
     * con la hora de la posición) y el barrido la cierra en su siguiente pasada.
     */
    @Test
    void laPosicionAtrasadaAbreYElBarridoLaCierra() {
        sonLas("2026-12-14T16:00:00Z");
        var atrasada =
                new PosicionEvaluada(
                        mundo.id,
                        java.time.OffsetDateTime.parse("2026-12-14T07:00:00-05:00"),
                        -0.18,
                        -78.48,
                        30d);

        StepVerifier.create(mundo.regla.evaluar(atrasada)).expectNextCount(1).verifyComplete();

        cierra();
    }
}
