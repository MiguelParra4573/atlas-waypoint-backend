package com.promethea.atlas.waypoint.fleet.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.domain.Driver;
import com.promethea.atlas.waypoint.fleet.domain.DriverAssignment;
import com.promethea.atlas.waypoint.fleet.domain.DriverNotFoundException;
import com.promethea.atlas.waypoint.fleet.domain.DuplicateDocumentException;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class DriverServiceTests {

    private static final Clock RELOJ =
            Clock.fixed(Instant.parse("2026-06-01T10:00:00Z"), ZoneOffset.UTC);

    private DriverStore store;
    private DriverAssignmentStore asignaciones;
    private DriverService service;

    @BeforeEach
    void setUp() {
        store = mock(DriverStore.class);
        asignaciones = mock(DriverAssignmentStore.class);
        service = new DriverService(store, asignaciones, RELOJ);
    }

    @Test
    void crearSinDocumentoNoConsultaLaUnicidad() {
        when(store.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(service.crear("Ana Gómez", null))
                .assertNext(
                        d -> {
                            assertThat(d.fullName()).isEqualTo("Ana Gómez");
                            assertThat(d.document()).isNull();
                        })
                .verifyComplete();

        verify(store, never()).existeDocumento(anyString());
    }

    @Test
    void crearConDocumentoRepetidoFallaSinGuardar() {
        when(store.existeDocumento("CC-1001")).thenReturn(Mono.just(true));

        StepVerifier.create(service.crear("Ana Gómez", "CC-1001"))
                .expectError(DuplicateDocumentException.class)
                .verify();

        verify(store, never()).guardar(any());
    }

    @Test
    void listarDevuelveLaPaginaConSuTotal() {
        PageParams pagina = new PageParams(1, 2);
        when(store.listar(pagina, null))
                .thenReturn(Flux.just(Driver.nuevo("Ana", null), Driver.nuevo("Luis", null)));
        when(store.contar(null)).thenReturn(Mono.just(5L));

        StepVerifier.create(service.listar(pagina, null))
                .assertNext(
                        r -> {
                            assertThat(r.items())
                                    .extracting(Driver::fullName)
                                    .containsExactly("Ana", "Luis");
                            assertThat(r.page()).isEqualTo(1);
                            assertThat(r.size()).isEqualTo(2);
                            assertThat(r.total()).isEqualTo(5L);
                        })
                .verifyComplete();
    }

    @Test
    void editarCambiaNombreYDocumento() {
        UUID id = UUID.randomUUID();
        when(store.buscarPorId(id))
                .thenReturn(Mono.just(new Driver(id, "Ana", "CC-1", null, true)));
        when(store.existeDocumentoDeOtro("CC-2", id)).thenReturn(Mono.just(false));
        when(store.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(service.editar(id, "Ana María", "CC-2"))
                .assertNext(
                        d -> {
                            assertThat(d.id()).isEqualTo(id);
                            assertThat(d.fullName()).isEqualTo("Ana María");
                            assertThat(d.document()).isEqualTo("CC-2");
                        })
                .verifyComplete();
    }

    @Test
    void editarConDocumentoDeOtroFallaSinGuardar() {
        UUID id = UUID.randomUUID();
        when(store.buscarPorId(id)).thenReturn(Mono.just(new Driver(id, "Ana", null, null, true)));
        when(store.existeDocumentoDeOtro("CC-2", id)).thenReturn(Mono.just(true));

        StepVerifier.create(service.editar(id, "Ana", "CC-2"))
                .expectError(DuplicateDocumentException.class)
                .verify();

        verify(store, never()).guardar(any());
    }

    @Test
    void editarInexistenteFalla() {
        UUID id = UUID.randomUUID();
        when(store.buscarPorId(id)).thenReturn(Mono.empty());

        StepVerifier.create(service.editar(id, "Ana", null))
                .expectError(DriverNotFoundException.class)
                .verify();
    }

    @Test
    void desactivarLiberaLaAsignacionVigente() {
        UUID id = UUID.randomUUID();
        DriverAssignment vigente =
                DriverAssignment.nueva(
                        id, UUID.randomUUID(), OffsetDateTime.parse("2026-01-01T00:00:00Z"));
        when(store.buscarPorId(id)).thenReturn(Mono.just(new Driver(id, "Ana", null, null, true)));
        when(asignaciones.vigenteDelConductor(id)).thenReturn(Mono.just(vigente));
        when(asignaciones.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
        when(store.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(service.desactivar(id))
                .assertNext(d -> assertThat(d.active()).isFalse())
                .verifyComplete();

        verify(asignaciones).guardar(vigente.cerrada(OffsetDateTime.now(RELOJ)));
    }

    @Test
    void desactivarSinAsignacionSoloCambiaElEstado() {
        UUID id = UUID.randomUUID();
        when(store.buscarPorId(id)).thenReturn(Mono.just(new Driver(id, "Ana", null, null, true)));
        when(asignaciones.vigenteDelConductor(id)).thenReturn(Mono.empty());
        when(store.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(service.desactivar(id))
                .assertNext(d -> assertThat(d.active()).isFalse())
                .verifyComplete();

        verify(asignaciones, never()).guardar(any());
    }

    @Test
    void desactivarUnoInactivoNoHaceNada() {
        UUID id = UUID.randomUUID();
        when(store.buscarPorId(id)).thenReturn(Mono.just(new Driver(id, "Ana", null, null, false)));

        StepVerifier.create(service.desactivar(id))
                .assertNext(d -> assertThat(d.active()).isFalse())
                .verifyComplete();

        verify(store, never()).guardar(any());
    }

    @Test
    void reactivarVuelveAHabilitarAlConductor() {
        UUID id = UUID.randomUUID();
        when(store.buscarPorId(id)).thenReturn(Mono.just(new Driver(id, "Ana", null, null, false)));
        when(store.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(service.reactivar(id))
                .assertNext(d -> assertThat(d.active()).isTrue())
                .verifyComplete();
    }
}
