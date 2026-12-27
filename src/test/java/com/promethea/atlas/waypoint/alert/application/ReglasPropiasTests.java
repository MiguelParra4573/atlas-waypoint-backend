package com.promethea.atlas.waypoint.alert.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlertaInvalidaException;
import com.promethea.atlas.waypoint.alert.domain.ReglaPropiaNoEncontradaException;
import java.time.Clock;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class ReglasPropiasTests {

    private final ReglaPropiaStore store = mock(ReglaPropiaStore.class);
    private final TiposDeVehiculo tipos = mock(TiposDeVehiculo.class);
    private final ReglasDeAlerta reglas = mock(ReglasDeAlerta.class);
    private final ZonaDeRestriccion zona = mock(ZonaDeRestriccion.class);
    private final ReglasPropias propias =
            new ReglasPropias(store, tipos, reglas, zona, Clock.systemUTC());

    private final UUID id = UUID.randomUUID();

    @BeforeEach
    void preparar() {
        when(tipos.existe("MOTORCYCLE")).thenReturn(Mono.just(true));
        when(tipos.existe("CAR")).thenReturn(Mono.just(true));
        when(tipos.existe("NAVE")).thenReturn(Mono.just(false));
        when(store.crear(any())).thenReturn(Mono.empty());
        when(store.actualizar(any())).thenReturn(Mono.just(true));
        when(store.condicionDe(id)).thenReturn(Mono.just(AlertType.SPEEDING));
    }

    private static CambioDeReglaPropia cambio(
            String tipo, String nombre, List<String> vehiculos, Integer limite) {
        return new CambioDeReglaPropia(
                tipo, nombre, vehiculos, new CambioDeRegla(true, "HIGH", 3, null, limite, null));
    }

    private static CambioDeReglaPropia motos() {
        return cambio("SPEEDING", "  Motos  ", List.of("MOTORCYCLE", "CAR", "CAR"), 60);
    }

    private static void esperar422(Mono<?> accion, String campo) {
        StepVerifier.create(accion)
                .expectErrorSatisfies(
                        error ->
                                assertThat(((ReglaDeAlertaInvalidaException) error).campo())
                                        .contains(campo))
                .verify();
    }

    @Test
    void crearRecortaElNombreOrdenaLosTiposEInvalidaLaCache() {
        ReglaDeAlerta creada = propias.crear(motos(), null).block();

        assertThat(creada.name()).isEqualTo("Motos");
        assertThat(creada.id()).isNotNull();
        assertThat(creada.deFabrica()).isFalse();
        assertThat(creada.vehicleTypes()).containsExactly("CAR", "MOTORCYCLE");
        verify(reglas).invalidar();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"GEOFENCE_EXIT", "DELIVERY_DELAYED", "OTRO"})
    void condicionNoAdmitidaEs422EnType(String tipo) {
        esperar422(propias.crear(cambio(tipo, "Motos", List.of("CAR"), 60), null), "type");
        verify(store, never()).crear(any());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "--- !"})
    void nombreSinLetrasNiNumerosEs422(String nombre) {
        esperar422(propias.crear(cambio("SPEEDING", nombre, List.of("CAR"), 60), null), "name");
    }

    @Test
    void nombreDeMasDe120Es422() {
        esperar422(
                propias.crear(cambio("SPEEDING", "a".repeat(121), List.of("CAR"), 60), null),
                "name");
    }

    @Test
    void sinTiposOConUnoQueNoExisteEs422EnVehicleTypes() {
        for (List<String> vehiculos :
                Arrays.asList(
                        null,
                        List.<String>of(),
                        Arrays.asList((String) null),
                        List.of("CAR", "NAVE"))) {
            esperar422(
                    propias.crear(cambio("SPEEDING", "Motos", vehiculos, 60), null),
                    "vehicleTypes");
        }
        verify(store, never()).crear(any());
    }

    @Test
    void losRangosSonLosDeLaDeFabrica() {
        esperar422(
                propias.crear(cambio("SPEEDING", "Motos", List.of("CAR"), 300), null),
                "limiteGlobalKmh");
        esperar422(
                propias.crear(cambio("NO_SIGNAL", "Motos", List.of("CAR"), 60), null),
                "lecturasDeExceso");
    }

    private static CambioDeReglaPropia deZona(UUID geocerca, String nombre, boolean activa) {
        return new CambioDeReglaPropia(
                "ZONE_ENTRY",
                nombre,
                List.of("CAR"),
                new CambioDeRegla(activa, "HIGH", null, null, null, null),
                geocerca.toString(),
                null);
    }

    /** Desactivada responde {@code false}; una que ya no está, vacío. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void sinZonaActivaLaReglaSeApagaYSeRenombraSiConservaSuGeocerca(boolean desactivada) {
        UUID geocerca = UUID.randomUUID();
        UUID otra = UUID.randomUUID();
        Mono<Boolean> sinZona = desactivada ? Mono.just(false) : Mono.empty();
        when(zona.activa(any())).thenReturn(sinZona);
        when(store.condicionDe(id)).thenReturn(Mono.just(AlertType.ZONE_ENTRY));
        when(store.geocercaDe(id)).thenReturn(Mono.just(geocerca));

        ReglaDeAlerta apagada =
                propias.editar(id, deZona(geocerca, "Puerto cerrado", false), null).block();

        assertThat(apagada.enabled()).isFalse();
        assertThat(apagada.name()).isEqualTo("Puerto cerrado");
        esperar422(propias.editar(id, deZona(geocerca, "Puerto", true), null), "geofenceId");
        esperar422(propias.editar(id, deZona(otra, "Puerto", false), null), "geofenceId");
        esperar422(propias.crear(deZona(geocerca, "Puerto", false), null), "geofenceId");
    }

    @Test
    void editarNoCambiaLaCondicion() {
        esperar422(
                propias.editar(id, cambio("LONG_STOP", "Motos", List.of("CAR"), 60), null), "type");
        verify(store, never()).actualizar(any());
    }

    @Test
    void editarUnaQueNoEsPropiaEs404() {
        UUID otra = UUID.randomUUID();
        when(store.condicionDe(otra)).thenReturn(Mono.empty());

        StepVerifier.create(propias.editar(otra, motos(), null))
                .expectError(ReglaPropiaNoEncontradaException.class)
                .verify();
    }

    @Test
    void editarYBorrarInvalidanLaCache() {
        when(store.borrar(id)).thenReturn(Mono.just(true));

        propias.editar(id, motos(), null).block();
        propias.borrar(id).block();

        verify(reglas, org.mockito.Mockito.times(2)).invalidar();
    }

    @Test
    void borrarUnaQueNoEsPropiaEs404() {
        when(store.borrar(id)).thenReturn(Mono.just(false));

        StepVerifier.create(propias.borrar(id))
                .expectError(ReglaPropiaNoEncontradaException.class)
                .verify();
        verify(reglas, never()).invalidar();
    }
}
