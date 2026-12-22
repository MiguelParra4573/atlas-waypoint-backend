package com.promethea.atlas.waypoint.delivery.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class DeliveryWindowTemplateTests {

    @Test
    void finIgualOAnteriorAlInicioSeRechaza() {
        assertThatThrownBy(
                        () ->
                                DeliveryWindowTemplate.nueva(
                                        "Mala", LocalTime.of(12, 0), LocalTime.of(8, 0)))
                .isInstanceOf(InvalidTemplateRangeException.class);
        assertThatThrownBy(
                        () ->
                                DeliveryWindowTemplate.nueva(
                                        "Igual", LocalTime.of(8, 0), LocalTime.of(8, 0)))
                .isInstanceOf(InvalidTemplateRangeException.class);
    }

    @Test
    void armaLaVentanaEnLaZonaDeGuayaquil() {
        var plantilla =
                DeliveryWindowTemplate.nueva("Mañana", LocalTime.of(8, 0), LocalTime.of(12, 0));
        LocalDate fecha = LocalDate.of(2026, 12, 12);

        assertThat(plantilla.inicioEn(fecha).toString()).isEqualTo("2026-12-12T08:00-05:00");
        assertThat(plantilla.finEn(fecha).toString()).isEqualTo("2026-12-12T12:00-05:00");
    }
}
