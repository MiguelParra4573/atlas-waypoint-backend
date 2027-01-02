package com.promethea.atlas.waypoint.place;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.place.application.AddressLocation;
import com.promethea.atlas.waypoint.place.application.AddressLookup;
import com.promethea.atlas.waypoint.place.application.AddressMatch;
import com.promethea.atlas.waypoint.place.application.AddressMatch.Status;
import com.promethea.atlas.waypoint.place.domain.InvalidPlaceSearchException;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.test.StepVerifier;

/** La dirección escrita de un paquete contra Postgres real. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class AddressLookupTests {

    @Autowired AddressLookup buscador;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;

    @BeforeEach
    void sembrar() {
        limpiador.limpiar();
        lugar("Avenida Amazonas N34-120", "ADDRESS", "Iñaquito", -0.1800);
        lugar("Vicente Ramón Roca N21-293", "ADDRESS", "Mariscal Sucre", -0.2070);
        // El mismo número dos veces a pocos metros, y otro homónimo lejos.
        lugar("Calle Imbabura N1-65", "ADDRESS", "Centro Histórico", -0.2200);
        lugar("Imbabura N1-65", "ADDRESS", "Centro Histórico", -0.2201);
        lugar("Gonzalo Pizarro N1-10", "ADDRESS", "Tumbaco", -0.2130);
        lugar("Gonzalo Pizarro N1-10", "ADDRESS", "Píntag", -0.3700);
        lugar("Avenida Amazonas", "STREET", "Iñaquito", -0.1750);
        lugar("Avenida Amazonas y Atahualpa", "INTERSECTION", "Iñaquito", -0.1760);
        lugar("Naciones Unidas y Río Amazonas", "INTERSECTION", "Iñaquito", -0.1770);
        lugar("Reservorio de Cumbayá", "POI", "Cumbayá", -0.2000);
        lugar("La Carolina", "POI", "Iñaquito", -0.1830);
        lugar("La Carolina", "NEIGHBORHOOD", "Calderón", -0.0900);
    }

    private void lugar(String nombre, String clase, String sector, double lat) {
        db.sql(
                        """
                        INSERT INTO place (name, kind, sector, lat, lon,
                            min_lat, min_lon, max_lat, max_lon, rank)
                        VALUES (:nombre, :clase, :sector, :lat, -78.48, :lat, -78.48, :lat, -78.48, 5)
                        """)
                .bind("nombre", nombre)
                .bind("clase", clase)
                .bind("sector", sector)
                .bind("lat", lat)
                .fetch()
                .rowsUpdated()
                .block();
    }

    private AddressMatch buscar(String texto) {
        return Objects.requireNonNull(buscador.buscar(List.of(texto)).block(Duration.ofSeconds(10)))
                .get(0);
    }

    private static void resuelta(AddressMatch hallado, String texto) {
        assertThat(hallado.status()).isEqualTo(Status.RESOLVED);
        assertThat(Objects.requireNonNull(hallado.location()).text()).startsWith(texto);
        assertThat(hallado.candidates()).isEmpty();
    }

    private static List<String> candidatos(AddressMatch hallado) {
        assertThat(hallado.status()).isEqualTo(Status.AMBIGUOUS);
        assertThat(hallado.location()).isNull();
        assertThat(hallado.candidates()).hasSizeBetween(1, AddressLookup.CANDIDATOS_MAXIMOS);
        return hallado.candidates().stream().map(AddressLocation::text).toList();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "Avenida Amazonas N34-120",
                "Av. Amazonas N34-120 y Atahualpa",
                "AV.AMAZONAS n34 120",
                "  avda   amazonas  N 34 - 120, Quito ",
                "Amazonas N34-120, Iñaquito",
                "Amazonas N34-120 Quito Ecuador",
                "Av. Amazonas, N34-120, edificio azul",
            })
    void unaSolaCoincidenciaDeCalleYNumeroSeResuelve(String texto) {
        resuelta(buscar(texto), "Avenida Amazonas N34-120");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "vicente ramon roca n21-293",
                "C. Vicente Ramón Roca N21 293",
                "Cll. Vicente Ramon Roca N21-293",
            })
    void toleraTildesYAbreviaturas(String texto) {
        resuelta(buscar(texto), "Vicente Ramón Roca N21-293");
    }

    @Test
    void dosPuntosAPocosMetrosCuentanComoUno() {
        AddressMatch hallado = buscar("Imbabura N1-65");

        assertThat(hallado.status()).isEqualTo(Status.RESOLVED);
        assertThat(Objects.requireNonNull(hallado.location()).text()).contains("Imbabura N1-65");
    }

    @Test
    void elMismoNumeroEnDosParroquiasEsAmbiguoSalvoQueSeDigaCual() {
        assertThat(candidatos(buscar("Gonzalo Pizarro N1-10"))).hasSize(2);
        resuelta(buscar("Gonzalo Pizarro N1-10, Tumbaco"), "Gonzalo Pizarro N1-10, Tumbaco");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                // Número que no está, parte del nombre, otra parroquia.
                "Av. Amazonas N34-121",
                "Roca N21-293",
                "Amazonas N34-120, Tumbaco",
                // Sin número: la calle, y una esquina que no está.
                "Av. Amazonas",
                "Amazonas y Colón",
                // Nombre repetido en dos sitios lejanos.
                "La Carolina",
            })
    void loQueNoEsInequivocoQuedaParaElegir(String texto) {
        candidatos(buscar(texto));
    }

    @Test
    void conUnNumeroDesconocidoOfreceLaEsquinaAntesQueLaCalle() {
        assertThat(candidatos(buscar("Av. Amazonas N99-1 y Atahualpa")).get(0))
                .startsWith("Avenida Amazonas y Atahualpa");
    }

    @Test
    void unaEsquinaConocidaSeResuelveEnCualquierOrden() {
        resuelta(buscar("Río Amazonas y Naciones Unidas"), "Naciones Unidas y Río Amazonas");
    }

    @Test
    void unNombreExactoYUnicoSeResuelveSalvoQueSePidaUnaCalle() {
        resuelta(buscar("reservorio de cumbaya"), "Reservorio de Cumbayá");
        candidatos(buscar("Calle Reservorio de Cumbayá"));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {"Zzyzx N34-120", "lugar inexistente", "", "   ", "y", "N34-120", "a\0b"})
    void loQueNoCorrespondeANadaNoSeEncuentra(String texto) {
        AddressMatch hallado = buscar(texto);

        assertThat(hallado.status()).isEqualTo(Status.NOT_FOUND);
        assertThat(hallado.location()).isNull();
        assertThat(hallado.candidates()).isEmpty();
    }

    @Test
    void masDeDoscientosCaracteresNoSeBusca() {
        String texto = "Avenida Amazonas N34-120 " + "x".repeat(AddressLookup.LARGO_MAXIMO);

        assertThat(buscar(texto).status()).isEqualTo(Status.NOT_FOUND);
    }

    @Test
    void respondeEnElMismoOrdenYConCadaTextoTalCualAunqueSeRepita() {
        List<String> textos =
                List.of("Imbabura N1-65", "", "Av. Amazonas N34-120", "IMBABURA  N1-65");

        StepVerifier.create(buscador.buscar(textos))
                .assertNext(
                        hallados -> {
                            assertThat(hallados)
                                    .extracting(AddressMatch::address)
                                    .containsExactlyElementsOf(textos);
                            assertThat(hallados)
                                    .extracting(AddressMatch::status)
                                    .containsExactly(
                                            Status.RESOLVED,
                                            Status.NOT_FOUND,
                                            Status.RESOLVED,
                                            Status.RESOLVED);
                        })
                .verifyComplete();
    }

    @Test
    void sinDireccionesNoHayNadaQueBuscar() {
        StepVerifier.create(buscador.buscar(List.of())).expectNext(List.of()).verifyComplete();
    }

    @Test
    void masDeQuinientasSeRechazan() {
        List<String> textos =
                Collections.nCopies(AddressLookup.DIRECCIONES_MAXIMAS + 1, "Imbabura N1-65");

        StepVerifier.create(buscador.buscar(textos))
                .expectError(InvalidPlaceSearchException.class)
                .verify();
    }
}
