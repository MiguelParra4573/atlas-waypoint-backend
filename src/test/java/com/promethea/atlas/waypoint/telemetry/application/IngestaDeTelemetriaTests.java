package com.promethea.atlas.waypoint.telemetry.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.telemetry.domain.Position;
import com.promethea.atlas.waypoint.telemetry.domain.VehiculoDesconocidoException;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class IngestaDeTelemetriaTests {

    private final FlotaConocida flota = mock(FlotaConocida.class);
    private final HistorialDePosiciones historial = mock(HistorialDePosiciones.class);
    private final IngestaDeTelemetria ingesta = new IngestaDeTelemetria(flota, historial);

    private final Position posicion =
            Position.deTelemetria(
                    UUID.randomUUID(),
                    OffsetDateTime.parse("2026-12-15T10:00:00Z"),
                    new BigDecimal("-12.05"),
                    new BigDecimal("-77.04"),
                    new BigDecimal("40"),
                    (short) 90);

    @BeforeEach
    void preparar() {
        when(flota.existe(any())).thenReturn(Mono.just(true));
    }

    @Test
    void aceptaUnaLecturaNueva() {
        when(historial.guardar(any())).thenReturn(Mono.just(true));

        StepVerifier.create(ingesta.ingerir(posicion))
                .expectNext(ResultadoDeIngesta.ACEPTADA)
                .verifyComplete();
    }

    @Test
    void unDuplicadoNoEsUnError() {
        when(historial.guardar(any())).thenReturn(Mono.just(false));

        StepVerifier.create(ingesta.ingerir(posicion))
                .expectNext(ResultadoDeIngesta.DUPLICADA)
                .verifyComplete();
    }

    @Test
    void vehiculoDesconocidoNoSeGuarda() {
        when(flota.existe(any())).thenReturn(Mono.just(false));

        StepVerifier.create(ingesta.ingerir(posicion))
                .expectError(VehiculoDesconocidoException.class)
                .verify();
        verify(historial, never()).guardar(any());
    }

    @Test
    void siLaBaseFallaElErrorSale() {
        when(historial.guardar(any()))
                .thenReturn(Mono.error(new IllegalStateException("sin conexión")));

        StepVerifier.create(ingesta.ingerir(posicion))
                .expectError(IllegalStateException.class)
                .verify();
    }

    /*
    ESQUELETO · pruebas de P11   (G-WPT-019)
    Prepara   Mocks de UltimasPosiciones y EventosDeFlota, y el servicio con cuatro argumentos.
    1 posicionNuevaSePublica: guardarSiEsMasNueva da true; se publica un evento POSICION.
    2 posicionViejaNoSePublica: da false; ACEPTADA y nunca publicar.
    3 duplicadaNoTocaRedis: historial da false; nunca guardarSiEsMasNueva.
    */
    @Test
    void posicionNuevaSePublica() {}

    @Test
    void posicionViejaNoSePublica() {}

    @Test
    void duplicadaNoTocaRedis() {}
}
