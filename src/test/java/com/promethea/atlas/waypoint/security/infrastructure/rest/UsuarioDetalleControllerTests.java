package com.promethea.atlas.waypoint.security.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.Permission;
import com.promethea.atlas.waypoint.security.infrastructure.persistence.AppUserRepository;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Datos del usuario: alta con datos, detalle, edición y perfil propio, con Postgres. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class UsuarioDetalleControllerTests {

    private static final String CEDULA = "1710034065";

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired AppUserRepository usuarios;
    @Autowired TokensDePrueba tokens;

    private UUID jefa;

    /** Las peticiones las hace una gestora que existe en la base. */
    @BeforeEach
    void prepararBase() {
        limpiador.limpiar();
        jefa = guardar("jefa@flota.com", "ADMIN");
        client = client.mutate().defaultHeaders(h -> h.setBearerAuth(tokenDe(jefa))).build();
    }

    @Test
    void elAltaGuardaLosDatosNormalizadosYLaListaNoTraeLaCedula() {
        Map<String, Object> alta = datos("ana@flota.com", "DESPACHADOR");
        alta.put("phone", "+593 99 123-4567");
        alta.put("jobTitle", "  Despachadora de turno  ");
        alta.put("document", "171003406-5");

        String cuerpo =
                client.post()
                        .uri("/users")
                        .bodyValue(alta)
                        .exchange()
                        .expectStatus()
                        .isCreated()
                        .expectBody(String.class)
                        .returnResult()
                        .getResponseBody();

        assertThat(cuerpo)
                .contains("\"phone\":\"0991234567\"")
                .contains("\"jobTitle\":\"Despachadora de turno\"")
                .contains("\"lastLoginAt\":null")
                .contains("\"mustChangePassword\":true")
                .doesNotContain("document")
                .doesNotContain(CEDULA);
        AppUser ana = Objects.requireNonNull(usuarios.findByEmail("ana@flota.com").block());
        assertThat(ana.document()).isEqualTo(CEDULA);

        client.get()
                .uri("/users")
                .exchange()
                .expectBody(String.class)
                .value(
                        lista ->
                                assertThat(lista)
                                        .contains("\"phone\":\"0991234567\"")
                                        .doesNotContain("document")
                                        .doesNotContain(CEDULA));
        client.get()
                .uri("/users/{id}", ana.id())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.document")
                .isEqualTo(CEDULA)
                .jsonPath("$.passwordHash")
                .doesNotExist();
    }

    @Test
    void detalleYEdicionDeUnUsuarioInexistenteDan404() {
        client.get().uri("/users/{id}", UUID.randomUUID()).exchange().expectStatus().isNotFound();
        editar(UUID.randomUUID(), datos("ana@flota.com", "ADMIN")).expectStatus().isNotFound();
    }

    @Test
    void editarReemplazaTodoYBlancoQuedaNulo() {
        UUID ana = guardar("ana@flota.com", "DESPACHADOR");
        Map<String, Object> cambio = datos("Ana.Nueva@Flota.com", "SUPERVISOR");
        cambio.put("phone", "0987654321");
        cambio.put("jobTitle", "Supervisora");
        cambio.put("document", CEDULA);

        editar(ana, cambio)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.email")
                .isEqualTo("ana.nueva@flota.com")
                .jsonPath("$.role")
                .isEqualTo("SUPERVISOR")
                .jsonPath("$.document")
                .isEqualTo(CEDULA)
                .jsonPath("$.phone")
                .isEqualTo("0987654321");

        Map<String, Object> sinDatos = datos("ana.nueva@flota.com", "SUPERVISOR");
        sinDatos.put("phone", " ");
        sinDatos.put("jobTitle", "");
        editar(ana, sinDatos).expectStatus().isOk();

        AppUser guardada = leer(ana);
        assertThat(guardada.phone()).isNull();
        assertThat(guardada.jobTitle()).isNull();
        assertThat(guardada.document()).isNull();
        assertThat(guardada.passwordHash()).isEqualTo("hash");
        assertThat(guardada.updatedAt()).isAfter(guardada.createdAt());
    }

    @Test
    void correoYCedulaRepetidosDan409ConSuMensaje() {
        UUID ana = guardar("ana@flota.com", "DESPACHADOR");
        UUID beto = guardar("beto@flota.com", "DESPACHADOR");
        Map<String, Object> conCedula = datos("ana@flota.com", "DESPACHADOR");
        conCedula.put("document", CEDULA);
        editar(ana, conCedula).expectStatus().isOk();

        editar(beto, datos("ana@flota.com", "DESPACHADOR"))
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT)
                .expectBody()
                .jsonPath("$.detail")
                .value(d -> assertThat(d.toString()).contains("correo"));

        Map<String, Object> repetida = datos("beto@flota.com", "DESPACHADOR");
        repetida.put("document", CEDULA);
        editar(beto, repetida)
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT)
                .expectBody()
                .jsonPath("$.detail")
                .isEqualTo("Ya existe un usuario con esa cédula.");

        Map<String, Object> altaRepetida = datos("carla@flota.com", "DESPACHADOR");
        altaRepetida.put("document", CEDULA);
        client.post()
                .uri("/users")
                .bodyValue(altaRepetida)
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT)
                .expectBody()
                .jsonPath("$.detail")
                .isEqualTo("Ya existe un usuario con esa cédula.");
    }

    @Test
    void nadieCambiaSuPropioRolPeroSiSusDatos() {
        Map<String, Object> mismoRol = datos("jefa@flota.com", "ADMIN");
        mismoRol.put("phone", "0991234567");
        editar(jefa, mismoRol).expectStatus().isOk();
        guardar("otra@flota.com", "ADMIN");

        editar(jefa, datos("jefa@flota.com", "SUPERVISOR"))
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT)
                .expectBody()
                .jsonPath("$.detail")
                .value(d -> assertThat(d.toString()).contains("propio rol"));
        client.put()
                .uri("/users/{id}/role", jefa)
                .bodyValue(Map.of("role", "SUPERVISOR"))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT);

        assertThat(leer(jefa).role()).isEqualTo("ADMIN");
        assertThat(leer(jefa).phone()).isEqualTo("0991234567");
    }

    @Test
    void quitarleElRolAlUltimoGestorPorEdicionDa409YNoCambiaNada() {
        UUID ana = guardar("ana@flota.com", "SUPERVISOR");

        client.put()
                .uri("/users/{id}", jefa)
                .headers(h -> h.setBearerAuth(tokenDe(ana)))
                .bodyValue(datos("cambiada@flota.com", "SUPERVISOR"))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT)
                .expectBody()
                .jsonPath("$.detail")
                .value(d -> assertThat(d.toString()).contains("gestione usuarios"));

        assertThat(leer(jefa).email()).isEqualTo("jefa@flota.com");
        assertThat(leer(jefa).role()).isEqualTo("ADMIN");
    }

    @ParameterizedTest
    @CsvSource({
        "phone,022345678",
        "document,1710034066",
        "jobTitle,'Jefa\nde turno'",
        "fullName,Ana 2",
        "email,no-es-correo"
    })
    void cadaDatoInvalidoDa422ConSuCampo(String campo, String valor) {
        Map<String, Object> cambio = datos("jefa@flota.com", "ADMIN");
        cambio.put(campo, valor);

        editar(jefa, cambio)
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo(campo);
    }

    @Test
    void elCargoAdmiteHasta80Caracteres() {
        Map<String, Object> cambio = datos("jefa@flota.com", "ADMIN");
        cambio.put("jobTitle", "a".repeat(81));
        editar(jefa, cambio).expectStatus().isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);

        cambio.put("jobTitle", "a".repeat(80));
        editar(jefa, cambio).expectStatus().isOk();
    }

    @Test
    void cadaQuienVeSusDatosEnElPerfil() {
        UUID ana = guardar("ana@flota.com", "DESPACHADOR");
        Map<String, Object> cambio = datos("ana@flota.com", "DESPACHADOR");
        cambio.put("phone", "0991234567");
        cambio.put("jobTitle", "Despachadora");
        cambio.put("document", CEDULA);
        editar(ana, cambio).expectStatus().isOk();

        client.get()
                .uri("/auth/me")
                .headers(h -> h.setBearerAuth(tokenDe(ana)))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.phone")
                .isEqualTo("0991234567")
                .jsonPath("$.jobTitle")
                .isEqualTo("Despachadora")
                .jsonPath("$.document")
                .isEqualTo(CEDULA);
    }

    private WebTestClient.ResponseSpec editar(UUID id, Map<String, Object> cuerpo) {
        return client.put().uri("/users/{id}", id).bodyValue(cuerpo).exchange();
    }

    private AppUser leer(UUID id) {
        return Objects.requireNonNull(usuarios.findById(id).block());
    }

    private UUID guardar(String correo, String rol) {
        AppUser guardado =
                Objects.requireNonNull(
                        usuarios.save(AppUser.nuevo(correo, "Nombre", "hash", rol)).block());
        return Objects.requireNonNull(guardado.id());
    }

    private String tokenDe(UUID usuario) {
        return tokens.deUsuario(usuario, EnumSet.allOf(Permission.class));
    }

    private static Map<String, Object> datos(String correo, String rol) {
        return new HashMap<>(Map.of("email", correo, "fullName", "Ana Gómez", "role", rol));
    }
}
