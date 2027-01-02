package com.promethea.atlas.waypoint.delivery.infrastructure.alert;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.application.AlertService;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class AlertasDeEntregaAdapterTests {

    private final AlertService alertas = mock(AlertService.class);
    private final AlertasDeEntregaAdapter adaptador = new AlertasDeEntregaAdapter(alertas);

    private final UUID id = UUID.randomUUID();
    private final Delivery entrega =
            new Delivery(
                    id,
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    OffsetDateTime.parse("2026-12-15T08:00:00Z"),
                    OffsetDateTime.parse("2026-12-15T10:00:00Z"),
                    null,
                    com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus.DELIVERED,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null);

    @Test
    void cerradaCierraLasAlertasAbiertasDeLaEntrega() {
        when(alertas.resolverPorEntrega(id)).thenReturn(Mono.empty());

        StepVerifier.create(adaptador.cerrada(entrega)).verifyComplete();

        verify(alertas).resolverPorEntrega(id);
    }

    @Test
    void retrasadaNoHaceNada() {
        StepVerifier.create(adaptador.retrasada(entrega)).verifyComplete();
    }
}
