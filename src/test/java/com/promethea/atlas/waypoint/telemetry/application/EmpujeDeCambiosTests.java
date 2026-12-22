package com.promethea.atlas.waypoint.telemetry.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.telemetry.domain.EventoDeFlota;
import com.promethea.atlas.waypoint.telemetry.domain.TipoDeEventoDeFlota;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

class EmpujeDeCambiosTests {

    private final EventosDeFlota eventos = mock(EventosDeFlota.class);
    private final IdentidadesDeVehiculos identidades = mock(IdentidadesDeVehiculos.class);
    private final EmpujeDeCambios empuje = new EmpujeDeCambios(eventos, identidades);

    private final UUID vehicleId = UUID.randomUUID();

    private Map<String, Object> datosDeAlerta() {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("schemaVersion", 1);
        datos.put("id", UUID.randomUUID().toString());
        datos.put("vehicleId", vehicleId.toString());
        datos.put("deliveryId", null);
        datos.put("status", "ACTIVE");
        return datos;
    }

    private EventoDeFlota publicado() {
        var captor = ArgumentCaptor.forClass(EventoDeFlota.class);
        verify(eventos).publicar(captor.capture());
        return captor.getValue();
    }

    @Test
    void laAlertaSaleConLaPlacaDelVehiculo() {
        when(identidades.todas())
                .thenReturn(
                        Flux.just(
                                new IdentidadDeVehiculo(UUID.randomUUID(), "AAA-111", "ACTIVE"),
                                new IdentidadDeVehiculo(vehicleId, "ABC-123", "ACTIVE")));

        StepVerifier.create(empuje.alerta(vehicleId, datosDeAlerta())).verifyComplete();

        EventoDeFlota evento = publicado();
        assertThat(evento.tipo()).isEqualTo(TipoDeEventoDeFlota.ALERTA);
        assertThat(evento.vehicleId()).isEqualTo(vehicleId);
        assertThat(evento.datos()).containsEntry("plate", "ABC-123");
        assertThat(List.copyOf(evento.datos().keySet()))
                .containsExactly(
                        "schemaVersion", "id", "vehicleId", "plate", "deliveryId", "status");
    }

    @Test
    void sinVehiculoEnElCatalogoLaPlacaVaNulaPeroPresente() {
        when(identidades.todas()).thenReturn(Flux.empty());

        StepVerifier.create(empuje.alerta(vehicleId, datosDeAlerta())).verifyComplete();

        assertThat(publicado().datos()).containsKey("plate").containsEntry("plate", null);
    }

    @Test
    void siLaBusquedaDePlacaFallaLaAlertaSaleIgual() {
        when(identidades.todas()).thenReturn(Flux.error(new IllegalStateException("db")));

        StepVerifier.create(empuje.alerta(vehicleId, datosDeAlerta())).verifyComplete();

        assertThat(publicado().datos()).containsEntry("plate", null);
    }

    @Test
    void laEntregaSaleTalCualComoEventoDelivery() {
        Map<String, Object> datos = Map.of("schemaVersion", 1, "status", "DELAYED");

        StepVerifier.create(empuje.entrega(vehicleId, datos)).verifyComplete();

        EventoDeFlota evento = publicado();
        assertThat(evento.tipo()).isEqualTo(TipoDeEventoDeFlota.ENTREGA);
        assertThat(evento.datos()).isEqualTo(datos);
        verify(eventos).publicar(any());
    }
}
