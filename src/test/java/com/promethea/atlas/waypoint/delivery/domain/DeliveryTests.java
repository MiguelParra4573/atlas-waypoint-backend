package com.promethea.atlas.waypoint.delivery.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DeliveryTests {

    private static final OffsetDateTime INICIO = OffsetDateTime.parse("2026-12-12T08:00:00Z");

    private final UUID origen = UUID.randomUUID();
    private final UUID destino = UUID.randomUUID();

    @Test
    void ventanaInvertidaSeRechaza() {
        assertThatThrownBy(() -> Delivery.nueva(origen, destino, INICIO, INICIO.minusHours(1)))
                .isInstanceOfSatisfying(
                        InvalidDeliveryWindowException.class,
                        error -> assertThat(error.campo()).contains("plannedEnd"));
    }

    @Test
    void ventanaDeDuracionCeroSeRechaza() {
        assertThatThrownBy(() -> Delivery.nueva(origen, destino, INICIO, INICIO))
                .isInstanceOf(InvalidDeliveryWindowException.class);
    }

    @Test
    void conCargaNoCambiaElOriginal() {
        Delivery original = nueva();

        assertThat(original.conCarga(300).cargoKg()).isEqualTo(300);
        assertThat(original.cargoKg()).isNull();
        assertThatThrownBy(() -> original.conCarga(0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void soloPendienteAdmiteAsignacion() {
        Delivery pendiente = nueva();

        assertThat(pendiente.admiteAsignacion()).isTrue();
        assertThat(pendiente.enTransito(INICIO).admiteAsignacion()).isFalse();
        assertThat(pendiente.retrasada().admiteAsignacion()).isFalse();
        assertThat(pendiente.entregada(INICIO.plusHours(1)).admiteAsignacion()).isFalse();
    }

    private Delivery nueva() {
        return Delivery.nueva(origen, destino, INICIO, INICIO.plusHours(2));
    }

    @Test
    void reasignarElMismoVehiculoConservaLaLlegadaYOtroLaBorra() {
        UUID vehiculo = UUID.randomUUID();
        Delivery enSuOrigen =
                new Delivery(
                        UUID.randomUUID(),
                        vehiculo,
                        origen,
                        destino,
                        INICIO,
                        INICIO.plusHours(2),
                        null,
                        DeliveryStatus.PENDING,
                        null,
                        null,
                        INICIO,
                        null,
                        null,
                        null,
                        null);

        assertThat(enSuOrigen.asignadaA(vehiculo).originArrivedAt()).isEqualTo(INICIO);
        assertThat(enSuOrigen.asignadaA(UUID.randomUUID()).originArrivedAt()).isNull();
    }
}
