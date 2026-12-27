package com.promethea.atlas.waypoint.fleet.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

class SenalesDeDispositivosTests {

    private static final String IMEI = "490154203237518";
    private static final Instant INICIO = Instant.parse("2026-12-26T10:00:00Z");
    private static final LecturaAceptada LECTURA =
            new LecturaAceptada(INICIO, -0.18, -78.46, 30, 8d);

    /** Almacén en memoria que anota cada escritura y puede fallar o quedarse colgado. */
    private static final class Almacen implements SenalStore {
        final Map<String, EstadoDeConexion> filas = new HashMap<>();
        final List<Object> escrituras = new ArrayList<>();
        Mono<Void> respuesta = Mono.empty();
        boolean lanza;

        private Mono<Void> escribir(String imei, Object dato, EstadoDeConexion estado) {
            escrituras.add(dato);
            if (lanza) {
                throw new IllegalStateException("base caída");
            }
            return respuesta.doOnSuccess(
                    v -> filas.merge(imei, estado, EstadoDeConexion::combinar));
        }

        @Override
        public Mono<Void> guardarSenal(String imei, SenalDeDispositivo senal) {
            return escribir(imei, senal, new EstadoDeConexion(senal, null));
        }

        @Override
        public Mono<Void> guardarRechazo(String imei, RechazoDeDispositivo rechazo) {
            return escribir(imei, rechazo, new EstadoDeConexion(null, rechazo));
        }

        @Override
        public Mono<Map<String, EstadoDeConexion>> buscar(Collection<String> imeis) {
            if (lanza) {
                return Mono.error(new IllegalStateException("base caída"));
            }
            return Mono.just(new HashMap<>(filas));
        }
    }

    private static final class RelojDePrueba extends Clock {
        private Instant ahora = INICIO;

        void avanzar(int segundos) {
            ahora = ahora.plus(Duration.ofSeconds(segundos));
        }

        @Override
        public Instant instant() {
            return ahora;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return this;
        }
    }

    private final Almacen almacen = new Almacen();
    private final RelojDePrueba reloj = new RelojDePrueba();
    private final SenalesDeDispositivos senales = new SenalesDeDispositivos(almacen, reloj);

    private void aceptada() {
        senales.aceptada(IMEI, FuenteDeSenal.CELULAR, LECTURA);
    }

    private EstadoDeConexion estado() {
        return senales.deUno(IMEI).block();
    }

    @Test
    void seEscribeComoMuchoUnaVezCada30SegundosPeroSeLeeAlDia() {
        aceptada();
        for (int i = 0; i < 5; i++) {
            reloj.avanzar(5);
            aceptada();
        }

        assertThat(almacen.escrituras).hasSize(1);
        assertThat(estado().senal().recibida()).isEqualTo(INICIO.plusSeconds(25));

        reloj.avanzar(5);
        aceptada();
        assertThat(almacen.escrituras).hasSize(2);
    }

    @Test
    void cambiarDeEstadoSeEscribeEnseguida() {
        aceptada();
        reloj.avanzar(1);
        senales.rechazada(IMEI, MotivoDeRechazo.SIN_VEHICULO);
        reloj.avanzar(1);
        senales.rechazada(IMEI, MotivoDeRechazo.SIN_VEHICULO);
        reloj.avanzar(1);
        senales.rechazada(IMEI, MotivoDeRechazo.DEMASIADAS_LECTURAS);
        reloj.avanzar(1);
        aceptada();

        assertThat(almacen.escrituras).hasSize(4);
    }

    @Test
    void unTokenInvalidoNoBorraLaSenalNiFuerzaEscrituras() {
        aceptada();
        for (int i = 0; i < 5; i++) {
            reloj.avanzar(1);
            senales.rechazada(IMEI, MotivoDeRechazo.TOKEN_INVALIDO);
            aceptada();
        }

        assertThat(almacen.escrituras).hasSize(2);
        assertThat(estado().senal()).isNotNull();
        assertThat(estado().rechazo().motivo()).isEqualTo(MotivoDeRechazo.TOKEN_INVALIDO);
    }

    @Test
    void trasUnReinicioQuedaLoGuardado() {
        aceptada();
        reloj.avanzar(1);
        senales.rechazada(IMEI, MotivoDeRechazo.LECTURA_INVALIDA);

        var reiniciado = new SenalesDeDispositivos(almacen, reloj);

        EstadoDeConexion estado = reiniciado.deUno(IMEI).block();
        assertThat(estado.senal()).isEqualTo(estado().senal());
        assertThat(estado.rechazo()).isEqualTo(estado().rechazo());
    }

    @Test
    void siElAlmacenFallaNoSeEnteraQuienAnotaYSeLeeDeLaMemoria() {
        almacen.lanza = true;

        aceptada();
        reloj.avanzar(1);
        senales.rechazada(IMEI, MotivoDeRechazo.SIN_VEHICULO);

        assertThat(estado().senal()).isNotNull();
        assertThat(estado().rechazo()).isNotNull();
    }

    @Test
    void anotarNoEsperaAUnAlmacenColgado() {
        almacen.respuesta = Mono.never();

        aceptada();

        assertThat(almacen.escrituras).hasSize(1);
        assertThat(almacen.filas).isEmpty();
    }

    @Test
    void unImeiSinDatosDaElEstadoVacio() {
        assertThat(estado()).isEqualTo(EstadoDeConexion.SIN_DATOS);
    }
}
