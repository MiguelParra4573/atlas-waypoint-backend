package com.promethea.atlas.waypoint.alert.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlertaInvalidaException;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlertaNoEncontradaException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class ReglasDeAlertaTests {

    /** Un reloj que se mueve a mano. */
    private static final class RelojManual extends java.time.Clock {
        private Instant ahora = Instant.parse("2026-12-22T10:00:00Z");

        void avanzar(long segundos) {
            ahora = ahora.plusSeconds(segundos);
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public java.time.Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return ahora;
        }
    }

    private final AtomicInteger lecturas = new AtomicInteger();
    private final AtomicReference<Integer> lecturasDeExceso = new AtomicReference<>(3);
    private final AtomicReference<Boolean> baseCaida = new AtomicReference<>(false);
    private final RelojManual reloj = new RelojManual();

    private final ReglaDeAlertaStore store =
            new ReglaDeAlertaStore() {
                @Override
                public Flux<ReglaDeAlerta> listar() {
                    lecturas.incrementAndGet();
                    if (baseCaida.get()) {
                        return Flux.error(new IllegalStateException("base caida"));
                    }
                    var speeding = ReglasDePrueba.speeding(lecturasDeExceso.get(), 90);
                    return Flux.just(speeding);
                }

                @Override
                public Mono<ReglaDeAlerta> guardar(ReglaDeAlerta regla) {
                    lecturasDeExceso.set(regla.lecturasDeExceso());
                    return Mono.just(regla);
                }
            };

    private final ReglasDeAlerta reglas =
            new ReglasDeAlerta(store, ReglasDePrueba.sinTipos(), reloj);

    private static CambioDeRegla speeding(Integer lecturas, Integer limite) {
        return new CambioDeRegla(true, "HIGH", lecturas, null, limite, null);
    }

    @Test
    void laCacheEvitaLeerLaBaseEnCadaConsulta() {
        reglas.de(AlertType.SPEEDING).block();
        reglas.de(AlertType.SPEEDING).block();

        assertThat(lecturas).hasValue(1);
    }

    @Test
    void laCacheVenceALosDiezSegundos() {
        reglas.de(AlertType.SPEEDING).block();
        reloj.avanzar(11);
        lecturasDeExceso.set(5);

        StepVerifier.create(reglas.de(AlertType.SPEEDING))
                .expectNextMatches(r -> Integer.valueOf(5).equals(r.lecturasDeExceso()))
                .verifyComplete();
    }

    @Test
    void guardarInvalidaLaCache() {
        reglas.de(AlertType.SPEEDING).block();

        reglas.actualizar("SPEEDING", speeding(5, 100), UUID.randomUUID()).block();

        StepVerifier.create(reglas.de(AlertType.SPEEDING))
                .expectNextMatches(r -> Integer.valueOf(5).equals(r.lecturasDeExceso()))
                .verifyComplete();
        assertThat(lecturas).hasValue(2);
    }

    @Test
    void sinLaBaseSigueConLaUltimaCache() {
        reglas.de(AlertType.SPEEDING).block();
        reloj.avanzar(60);
        baseCaida.set(true);

        StepVerifier.create(reglas.de(AlertType.SPEEDING))
                .expectNextMatches(r -> Integer.valueOf(3).equals(r.lecturasDeExceso()))
                .verifyComplete();
    }

    @Test
    void sinLaBaseYSinCacheUsaLosValoresSembrados() {
        baseCaida.set(true);

        StepVerifier.create(reglas.de(AlertType.NO_SIGNAL))
                .expectNextMatches(r -> r.enabled() && Integer.valueOf(60).equals(r.sinSenalS()))
                .verifyComplete();
    }

    @Test
    void losTiposQueFaltanEnLaBaseTomanElSembrado() {
        StepVerifier.create(reglas.todas().map(ReglaDeAlerta::type).collectList())
                .expectNext(
                        java.util.Arrays.stream(AlertType.values())
                                .filter(tipo -> !tipo.soloDeReglaPropia())
                                .toList())
                .verifyComplete();
    }

    @Test
    void tipoDesconocidoEs404() {
        assertThatThrownBy(() -> reglas.actualizar("OTRO", speeding(3, 90), null).block())
                .isInstanceOf(ReglaDeAlertaNoEncontradaException.class);
    }

    @Test
    void rangosYParametrosAjenosDan422ConElCampo() {
        Map<String, CambioDeRegla> casos =
                Map.of(
                        "lecturasDeExceso",
                        speeding(0, 90),
                        "limiteGlobalKmh",
                        speeding(3, 300),
                        "paradaMinimaS",
                        new CambioDeRegla(true, "LOW", 3, 60, 90, null),
                        "severity",
                        new CambioDeRegla(true, "ALTA", 3, null, 90, null));
        casos.forEach(
                (campo, cambio) ->
                        assertThatThrownBy(
                                        () -> reglas.actualizar("SPEEDING", cambio, null).block())
                                .isInstanceOfSatisfying(
                                        ReglaDeAlertaInvalidaException.class,
                                        e -> assertThat(e.campo()).contains(campo)));
    }

    @Test
    void cadaTipoValidaSusLimites() {
        assertThatThrownBy(
                        () ->
                                reglas.actualizar(
                                                "LONG_STOP",
                                                new CambioDeRegla(
                                                        true, "LOW", null, 29, null, null),
                                                null)
                                        .block())
                .isInstanceOf(ReglaDeAlertaInvalidaException.class);
        assertThatThrownBy(
                        () ->
                                reglas.actualizar(
                                                "NO_SIGNAL",
                                                new CambioDeRegla(
                                                        true, "LOW", null, null, null, 14),
                                                null)
                                        .block())
                .isInstanceOf(ReglaDeAlertaInvalidaException.class);
        assertThat(
                        reglas.actualizar(
                                        "GEOFENCE_EXIT",
                                        new CambioDeRegla(false, "LOW", null, null, null, null),
                                        null)
                                .block())
                .extracting(ReglaDeAlerta::severity)
                .isEqualTo(AlertSeverity.LOW);
    }
}
