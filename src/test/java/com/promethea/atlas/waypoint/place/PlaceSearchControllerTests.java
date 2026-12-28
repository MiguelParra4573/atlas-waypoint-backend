package com.promethea.atlas.waypoint.place;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.security.domain.Permission;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;

/** GET /places contra Postgres real: la normalización y los índices son de la base. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class PlaceSearchControllerTests {

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired TokensDePrueba tokens;

    @BeforeEach
    void sembrar() {
        limpiador.limpiar();
        lugar("Naciones Unidas y Río Amazonas", "INTERSECTION", "Iñaquito", 4);
        lugar("Río Amazonas y Unión Nacional de Periodistas", "INTERSECTION", "Iñaquito", 7);
        lugar("Avenida Amazonas", "STREET", "La Concepción", 3);
        lugar("Cumbayá", "NEIGHBORHOOD", "Cumbayá", 1);
        lugar("Reservorio de Cumbayá", "POI", "Cumbayá", 3);
        lugar("Avenida de los Shyris", "STREET", "Jipijapa", 3);
        lugar("Avenida Mariana de Jesús", "STREET", "Rumipamba", 3);
        lugar("Parque La Carolina", "POI", "Iñaquito", 3);
        lugar("La Carolina", "NEIGHBORHOOD", "Iñaquito", 1);
        lugar("Calle A", "STREET", "Pifo", 6);
    }

    private void lugar(String nombre, String clase, String sector, int rango) {
        db.sql(
                        """
                        INSERT INTO place (name, kind, sector, lat, lon,
                            min_lat, min_lon, max_lat, max_lon, rank)
                        VALUES (:nombre, :clase, :sector, -0.18, -78.48,
                            -0.181, -78.481, -0.179, -78.479, :rango)
                        """)
                .bind("nombre", nombre)
                .bind("clase", clase)
                .bind("sector", sector)
                .bind("rango", rango)
                .fetch()
                .rowsUpdated()
                .block();
    }

    private WebTestClient.BodyContentSpec buscar(String texto) {
        return client.get()
                .uri("/places?q={q}", texto)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody();
    }

    private void primero(String texto, String nombre) {
        buscar(texto).jsonPath("$.items[0].name").isEqualTo(nombre);
    }

    @Test
    void devuelveElLugarCompleto() {
        buscar("naciones unidas")
                .jsonPath("$.items.length()")
                .isEqualTo(1)
                .jsonPath("$.items[0].id")
                .isNotEmpty()
                .jsonPath("$.items[0].name")
                .isEqualTo("Naciones Unidas y Río Amazonas")
                .jsonPath("$.items[0].kind")
                .isEqualTo("INTERSECTION")
                .jsonPath("$.items[0].sector")
                .isEqualTo("Iñaquito")
                .jsonPath("$.items[0].lat")
                .isEqualTo(-0.18)
                .jsonPath("$.items[0].lon")
                .isEqualTo(-78.48)
                .jsonPath("$.items[0].bounds.minLat")
                .isEqualTo(-0.181)
                .jsonPath("$.items[0].bounds.minLon")
                .isEqualTo(-78.481)
                .jsonPath("$.items[0].bounds.maxLat")
                .isEqualTo(-0.179)
                .jsonPath("$.items[0].bounds.maxLon")
                .isEqualTo(-78.479);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "Amazonas y Naciones Unidas",
                "naciones unidas amazonas",
                "AV. AMAZONAS Y AV. NACIONES UNIDAS",
                "amazonas e naciones unidas"
            })
    void lasPalabrasVanEnCualquierOrdenYElConectorNoEstorba(String texto) {
        buscar(texto)
                .jsonPath("$.items.length()")
                .isEqualTo(1)
                .jsonPath("$.items[0].name")
                .isEqualTo("Naciones Unidas y Río Amazonas");
    }

    @Test
    void noImportanLasTildesNiLasMayusculas() {
        primero("CUMBAYA", "Cumbayá");
        primero("jesus", "Avenida Mariana de Jesús");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Amazonsa y Naciones Unidas", "amazonas nacones unidas"})
    void toleraErratas(String texto) {
        primero(texto, "Naciones Unidas y Río Amazonas");
    }

    @Test
    void toleraLasLetrasQueSeConfundenYUnaLetraDeMenos() {
        primero("shiris", "Avenida de los Shyris");
        primero("cumvaya", "Cumbayá");
        primero("mariana de jeus", "Avenida Mariana de Jesús");
    }

    @ParameterizedTest
    @ValueSource(strings = {"asdf", "zzzz", "qwerty", "asdf qwerty"})
    void unTextoSinSentidoNoTraeNada(String texto) {
        lugar("Cruz Azul", "POI", "Pifo", 6);
        lugar("Rafael Alberti", "STREET", "Pifo", 6);
        lugar("Hospital IESS del Sur", "POI", "Pifo", 6);

        assertThat(nombres(texto)).isEmpty();
    }

    @Test
    void primeroLoQueEmpiezaComoLaBusquedaYLuegoElRango() {
        buscar("carolina")
                .jsonPath("$.items[0].name")
                .isEqualTo("La Carolina")
                .jsonPath("$.items[1].name")
                .isEqualTo("Parque La Carolina");
        // «Reservorio de Cumbayá» tiene mejor rango que nada, pero no empieza por lo escrito.
        primero("cumbaya", "Cumbayá");
    }

    @Test
    void lasAbreviaturasNoEstorbanYElSectorAyudaAAfinar() {
        buscar("av amazonas la concepcion")
                .jsonPath("$.items.length()")
                .isEqualTo(1)
                .jsonPath("$.items[0].name")
                .isEqualTo("Avenida Amazonas");
        primero("calle a", "Calle A");
    }

    @ParameterizedTest
    @ValueSource(strings = {"%%%", "___", "\\\\\\", "%_%", "¡¿?!"})
    void losComodinesNoTraenTodo(String texto) {
        assertThat(nombres(texto)).isEmpty();
    }

    private List<String> nombres(String texto) {
        return client
                .get()
                .uri("/places?q={q}", texto)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(Respuesta.class)
                .returnResult()
                .getResponseBody()
                .items()
                .stream()
                .map(Item::name)
                .toList();
    }

    record Respuesta(List<Item> items) {}

    record Item(String name) {}

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "am", "  am  "})
    void conMenosDeTresCaracteresDa422(String texto) {
        client.get()
                .uri("/places?q={q}", texto)
                .exchange()
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("q");
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc\u0000", "ama\u0007zonas"})
    void conCaracteresDeControlDa422(String texto) {
        client.get()
                .uri("/places?q={q}", texto)
                .exchange()
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("q");
    }

    @Test
    void sinTextoOConUnoEnormeDa422() {
        client.get().uri("/places").exchange().expectStatus().isEqualTo(422);
        client.get().uri("/places?q={q}", "a".repeat(101)).exchange().expectStatus().isEqualTo(422);
        buscar("a".repeat(100)).jsonPath("$.items").isEmpty();
    }

    @Test
    void elLimiteEsDiezPorDefectoYNoPasaDeVeinte() {
        for (int i = 0; i < 25; i++) {
            lugar("Pasaje Repetido " + i, "STREET", "Pifo", 6);
        }

        buscar("repetido").jsonPath("$.items.length()").isEqualTo(10);
        cuantos("repetido", 3, 3);
        cuantos("repetido", 500, 20);
        cuantos("repetido", 0, 1);
    }

    private void cuantos(String texto, int limite, int esperados) {
        client.get()
                .uri("/places?q={q}&limit={l}", texto, limite)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.items.length()")
                .isEqualTo(esperados);
    }

    @Test
    void sinCatalogoCargadoDevuelveListaVacia() {
        limpiador.limpiar();

        buscar("amazonas").jsonPath("$.items").isEmpty();
        buscar("amazonsa").jsonPath("$.items").isEmpty();
    }

    @Test
    void sinSesionDa401YSinPermisoDeCrearDa403() {
        client.mutate()
                .defaultHeaders(h -> h.remove(HttpHeaders.AUTHORIZATION))
                .build()
                .get()
                .uri("/places?q=amazonas")
                .exchange()
                .expectStatus()
                .isUnauthorized();
        con(Permission.VER_OPERACION).expectStatus().isForbidden();
        con(Permission.GESTIONAR_FLOTA).expectStatus().isForbidden();
        con(Permission.GESTIONAR_GEOCERCAS).expectStatus().isOk();
        con(Permission.GESTIONAR_ENTREGAS).expectStatus().isOk();
    }

    private WebTestClient.ResponseSpec con(Permission permiso) {
        String token = tokens.con(EnumSet.of(permiso));
        return client.get()
                .uri("/places?q=amazonas")
                .headers(h -> h.setBearerAuth(token))
                .exchange();
    }
}
