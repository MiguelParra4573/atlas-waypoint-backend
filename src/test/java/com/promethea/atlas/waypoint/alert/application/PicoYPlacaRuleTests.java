package com.promethea.atlas.waypoint.alert.application;

import static com.promethea.atlas.waypoint.alert.application.PicoYPlacaDePrueba.ZONA;
import static com.promethea.atlas.waypoint.alert.application.PicoYPlacaDePrueba.config;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Candidata;
import com.promethea.atlas.waypoint.alert.domain.ClaseDeFeriado;
import com.promethea.atlas.waypoint.alert.domain.Feriado;
import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import com.promethea.atlas.waypoint.fleet.domain.ExencionPicoPlaca;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class PicoYPlacaRuleTests {

    /** Lunes 14 de diciembre de 2026 a las 07:00 en Ecuador. */
    private static final String LUNES_7 = "2026-12-14T07:00:00-05:00";

    private static final LocalDate LUNES = LocalDate.of(2026, 12, 14);

    private final PicoYPlacaDePrueba mundo = new PicoYPlacaDePrueba();

    private PosicionEvaluada posicion(String ts, @Nullable Double velocidad) {
        return new PosicionEvaluada(mundo.id, OffsetDateTime.parse(ts), -0.18, -78.48, velocidad);
    }

    private void abre(PosicionEvaluada posicion) {
        StepVerifier.create(mundo.regla.evaluar(posicion))
                .expectNext(
                        Candidata.de(mundo.id, AlertType.PICO_Y_PLACA)
                                .conMotivo(MotivoDeAlerta.en(posicion.punto()).conZona("Centro")))
                .verifyComplete();
    }

    private void noAbre(PosicionEvaluada posicion) {
        StepVerifier.create(mundo.regla.evaluar(posicion)).verifyComplete();
    }

    /** La posición llega en su momento, sin atraso. */
    private void cesa(PosicionEvaluada posicion, boolean esperado) {
        mundo.ahora.set(posicion.ts().toInstant());
        StepVerifier.create(mundo.regla.cesa(posicion)).expectNext(esperado).verifyComplete();
    }

    @ParameterizedTest(name = "{0} abre={1}")
    @CsvSource({
        "2026-12-14T05:59:00-05:00,false",
        "2026-12-14T06:00:00-05:00,true",
        "2026-12-14T09:29:00-05:00,true",
        "2026-12-14T09:30:00-05:00,false",
        "2026-12-14T16:00:00-05:00,true",
        "2026-12-14T19:59:00-05:00,true",
        "2026-12-14T20:00:00-05:00,false",
        // En UTC ya es martes, en Ecuador todavía es lunes a las 19:30.
        "2026-12-15T00:30:00Z,true",
        // En UTC es lunes a las 11:00, las 06:00 de Ecuador.
        "2026-12-14T11:00:00Z,true",
        // En UTC es lunes, en Ecuador todavía es domingo.
        "2026-12-14T03:00:00Z,false",
        // Sábado.
        "2026-12-19T07:00:00-05:00,false"
    })
    void decideConLaHoraDeEcuadorDeLaPosicion(String ts, boolean abre) {
        if (abre) {
            abre(posicion(ts, 30d));
        } else {
            noAbre(posicion(ts, 30d));
        }
        cesa(posicion(ts, 30d), !abre);
    }

    @Test
    void fueraDeHorarioNoConsultaFeriadosVehiculoNiGeometria() {
        noAbre(posicion("2026-12-14T12:00:00-05:00", 30d));
        cesa(posicion("2026-12-14T12:00:00-05:00", 30d), true);

        verifyNoInteractions(mundo.feriadoStore, mundo.flota, mundo.zona);
    }

    @Test
    void necesitaCircularAUnKmPorHoraOMas() {
        abre(posicion(LUNES_7, 1d));
        noAbre(posicion(LUNES_7, 0.9));
        noAbre(posicion(LUNES_7, null));
    }

    @Test
    void detenerseEnLaZonaNoCierra() {
        cesa(posicion(LUNES_7, 0d), false);
        cesa(posicion(LUNES_7, null), false);
    }

    @ParameterizedTest(name = "{0} s de atraso: cierra={1}")
    @CsvSource({"0,true", "120,true", "121,false", "3600,false"})
    void unaPosicionAtrasadaDeFueraDeLaZonaNoCierra(long atraso, boolean cierra) {
        mundo.estaDentro(false);
        PosicionEvaluada vieja = posicion(LUNES_7, 30d);
        mundo.ahora.set(vieja.ts().toInstant().plusSeconds(atraso));

        StepVerifier.create(mundo.regla.cesa(vieja)).expectNext(cierra).verifyComplete();
    }

    @Test
    void fueraDeLaZonaNoAbreYCierra() {
        mundo.estaDentro(false);

        noAbre(posicion(LUNES_7, 30d));
        cesa(posicion(LUNES_7, 30d), true);
    }

    @ParameterizedTest
    @EnumSource(ClaseDeFeriado.class)
    void feriadoOSuspensionNoAbrenYCierran(ClaseDeFeriado clase) {
        mundo.esFeriado(Feriado.nuevo(LUNES, "Prueba", clase));

        noAbre(posicion(LUNES_7, 30d));
        cesa(posicion(LUNES_7, 30d), true);
    }

    @Test
    void otroDigitoNoAbreYCierra() {
        mundo.vehiculo("PBA1233", "VAN", true, null);

        noAbre(posicion(LUNES_7, 30d));
        cesa(posicion(LUNES_7, 30d), true);
    }

    @Test
    void elTipoExcluidoNoAbreYCierra() {
        mundo.configurada(config(true, ZONA, List.of("VAN")));

        noAbre(posicion(LUNES_7, 30d));
        cesa(posicion(LUNES_7, 30d), true);
    }

    @ParameterizedTest(name = "exento hasta {0}: abre={1}")
    @CsvSource(
            nullValues = "null",
            value = {"null,false", "2026-12-20,false", "2026-12-14,false", "2026-12-13,true"})
    void laExencionValeHastaSuUltimoDia(LocalDate hasta, boolean abre) {
        mundo.vehiculo("PBA1231", "VAN", true, new ExencionPicoPlaca("Salud", hasta));

        if (abre) {
            abre(posicion(LUNES_7, 30d));
        } else {
            noAbre(posicion(LUNES_7, 30d));
        }
        cesa(posicion(LUNES_7, 30d), !abre);
    }

    @Test
    void elDadoDeBajaNoAbreYCierra() {
        mundo.vehiculo("PBA1231", "VAN", false, null);

        noAbre(posicion(LUNES_7, 30d));
        cesa(posicion(LUNES_7, 30d), true);
    }

    @Test
    void elInexistenteNoAbreYCierra() {
        when(mundo.flota.porId(mundo.id)).thenReturn(Mono.empty());

        noAbre(posicion(LUNES_7, 30d));
        cesa(posicion(LUNES_7, 30d), true);
    }

    /** Zona cambiada por otra que no lo contiene, o desactivada: para fleet, no está dentro. */
    @Test
    void cambiarLaZonaCierraConLaSiguientePosicion() {
        cesa(posicion(LUNES_7, 30d), false);

        mundo.estaDentro(false);

        cesa(posicion(LUNES_7, 30d), true);
    }

    @Test
    void apagadaNoCreaPeroLasAbiertasCesanPorZonaOFranja() {
        mundo.configurada(config(false, ZONA, List.of()));

        noAbre(posicion(LUNES_7, 30d));
        cesa(posicion(LUNES_7, 30d), false);
        cesa(posicion("2026-12-14T09:30:00-05:00", 30d), true);
        mundo.estaDentro(false);
        cesa(posicion(LUNES_7, 30d), true);
    }

    @Test
    void sinZonaElegidaNoSeDecideNada() {
        mundo.configurada(config(false, null, List.of()));

        noAbre(posicion(LUNES_7, 30d));
        cesa(posicion(LUNES_7, 30d), false);
        cesa(posicion("2026-12-14T12:00:00-05:00", 30d), false);
        verifyNoInteractions(mundo.feriadoStore, mundo.flota, mundo.zona);
    }

    @Test
    void conLaBaseCaidaNoAbreNiCierraNiFalla() {
        mundo.sinBase();

        noAbre(posicion(LUNES_7, 30d));
        cesa(posicion(LUNES_7, 30d), false);
    }

    @Test
    void unFalloDeGeometriaNoCierra() {
        when(mundo.zona.zonaQueContiene(any(), any()))
                .thenReturn(Mono.error(new IllegalStateException("base")));

        noAbre(posicion(LUNES_7, 30d));
        cesa(posicion(LUNES_7, 30d), false);
    }
}
