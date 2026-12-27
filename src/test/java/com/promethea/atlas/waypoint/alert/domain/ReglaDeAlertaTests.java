package com.promethea.atlas.waypoint.alert.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReglaDeAlertaTests {

    private static final ReglaDeAlerta FABRICA = ReglaDeAlerta.porDefecto(AlertType.SPEEDING);

    private static ReglaDeAlerta propia(int limite) {
        return new ReglaDeAlerta(
                AlertType.SPEEDING,
                true,
                AlertSeverity.HIGH,
                3,
                null,
                limite,
                null,
                null,
                null,
                UUID.randomUUID(),
                "Motos",
                List.of("MOTORCYCLE"));
    }

    @Test
    void soloLaQueTieneNombreEsPropia() {
        assertThat(FABRICA.deFabrica()).isTrue();
        assertThat(propia(60).deFabrica()).isFalse();
    }

    @Test
    void enLaDeFabricaLaGeocercaManda() {
        assertThat(FABRICA.limiteDeVelocidad(120)).isEqualTo(120);
        assertThat(FABRICA.limiteDeVelocidad(30)).isEqualTo(30);
        assertThat(FABRICA.limiteDeVelocidad(null)).isEqualTo(90);
    }

    @Test
    void enUnaPropiaMandaElMenor() {
        assertThat(propia(60).limiteDeVelocidad(120)).isEqualTo(60);
        assertThat(propia(60).limiteDeVelocidad(30)).isEqualTo(30);
        assertThat(propia(60).limiteDeVelocidad(null)).isEqualTo(60);
    }

    @Test
    void elRespaldoDePicoYPlacaNaceApagado() {
        assertThat(ReglaDeAlerta.porDefecto(AlertType.PICO_Y_PLACA).enabled()).isFalse();
    }
}
