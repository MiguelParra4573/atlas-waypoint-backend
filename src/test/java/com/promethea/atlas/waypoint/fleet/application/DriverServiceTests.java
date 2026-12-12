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
import com.promethea.atlas.waypoint.fleet.domain.DuplicateDocumentException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class DriverServiceTests {

    private DriverStore store;
    private DriverService service;

    @BeforeEach
    void setUp() {
        store = mock(DriverStore.class);
        service = new DriverService(store);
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
        when(store.listar(pagina))
                .thenReturn(Flux.just(Driver.nuevo("Ana", null), Driver.nuevo("Luis", null)));
        when(store.contar()).thenReturn(Mono.just(5L));

        StepVerifier.create(service.listar(pagina))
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
}
