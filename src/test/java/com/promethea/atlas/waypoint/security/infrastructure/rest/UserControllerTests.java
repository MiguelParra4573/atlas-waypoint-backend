package com.promethea.atlas.waypoint.security.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.Permission;
import com.promethea.atlas.waypoint.security.infrastructure.persistence.AppUserRepository;
import java.net.URI;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class UserControllerTests {

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired AppUserRepository usuarios;
    @Autowired TokensDePrueba tokens;

    @BeforeEach
    void limpiarBase() {
        limpiador.limpiar();
        client =
                client.mutate()
                        .defaultHeaders(
                                h ->
                                        h.setBearerAuth(
                                                tokens.deUsuario(
                                                        UUID.randomUUID(),
                                                        EnumSet.allOf(Permission.class))))
                        .build();
    }

    @Test
    void altaDevuelve201SinElHash() {
        var resultado =
                client.post()
                        .uri("/users")
                        .bodyValue(alta("Ana@Flota.com", "DESPACHADOR"))
                        .exchange()
                        .expectStatus()
                        .isCreated()
                        .expectBody(String.class)
                        .returnResult();

        String cuerpo = Objects.requireNonNull(resultado.getResponseBody());
        URI location = resultado.getResponseHeaders().getLocation();
        AppUser guardado = Objects.requireNonNull(usuarios.findByEmail("ana@flota.com").block());

        assertThat(cuerpo)
                .contains("\"email\":\"ana@flota.com\"")
                .contains("\"role\":\"DESPACHADOR\"")
                .contains("\"active\":true")
                .contains("\"temporaryPassword\":\"")
                .doesNotContain("passwordHash")
                .doesNotContain("$2");
        assertThat(location).hasToString("/users/" + guardado.id());
        assertThat(guardado.passwordHash()).startsWith("$2");
    }

    @Test
    void laTemporalTiene16CaracteresYCoincideConElHash() {
        CreatedUserResponse cuerpo = crear("ana@flota.com", "ADMIN");

        String temporal = Objects.requireNonNull(cuerpo.temporaryPassword());
        AppUser guardado = Objects.requireNonNull(usuarios.findById(cuerpo.user().id()).block());

        assertThat(temporal).hasSize(16);
        assertThat(new BCryptPasswordEncoder().matches(temporal, guardado.passwordHash())).isTrue();
    }

    @Test
    void correoRepetidoDevuelve409SinSegundoUsuario() {
        crear("ana@flota.com", "ADMIN");

        client.post()
                .uri("/users")
                .bodyValue(alta("ANA@flota.com", "SUPERVISOR"))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT);

        assertThat(usuarios.count().block()).isEqualTo(1);
    }

    @Test
    void rolInexistenteDevuelve422() {
        client.post()
                .uri("/users")
                .bodyValue(alta("ana@flota.com", "CHOFER"))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("role");

        assertThat(usuarios.count().block()).isZero();
    }

    @Test
    void correoInvalidoDevuelve422() {
        client.post()
                .uri("/users")
                .bodyValue(alta("no-es-correo", "ADMIN"))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[*].field")
                .value(
                        new ParameterizedTypeReference<List<String>>() {},
                        campos -> assertThat(campos).containsExactly("email"));

        assertThat(usuarios.count().block()).isZero();
    }

    @Test
    void correoSinDominioConPuntoOSoloEspaciosEnElNombreDan422() {
        for (String malo : new String[] {"ana@flota", "ana@@flota.com", "ana flota@x.com"}) {
            client.post()
                    .uri("/users")
                    .bodyValue(alta(malo, "ADMIN"))
                    .exchange()
                    .expectStatus()
                    .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        }
        client.post()
                .uri("/users")
                .bodyValue(Map.of("email", "ana@flota.com", "fullName", "   ", "role", "ADMIN"))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("fullName");
    }

    @Test
    void nombreConNumerosDevuelve422EnFullName() {
        client.post()
                .uri("/users")
                .bodyValue(Map.of("email", "ana@flota.com", "fullName", "Ana 2", "role", "ADMIN"))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[*].field")
                .value(
                        new ParameterizedTypeReference<List<String>>() {},
                        campos -> assertThat(campos).containsExactly("fullName"));
    }

    @Test
    void elCorreoSeGuardaSinEspaciosYEnMinusculas() {
        CreatedUserResponse cuerpo = crear("  Ana@Flota.COM ", "ADMIN");

        assertThat(cuerpo.user().email()).isEqualTo("ana@flota.com");
        assertThat(usuarios.findByEmail("ana@flota.com").block()).isNotNull();
    }

    @Test
    void alCrearConTemporalQuedaLaMarcaDeCambioObligatorio() {
        UUID id = crear("ana@flota.com", "ADMIN").user().id();

        assertThat(Objects.requireNonNull(usuarios.findById(id).block()).mustChangePassword())
                .isTrue();
    }

    @Test
    void listaFiltraPorRolActivoYTexto() {
        UUID ana = crear("ana@flota.com", "ADMIN").user().id();
        crear("zeta@flota.com", "ADMIN");
        crear("beto@flota.com", "DESPACHADOR");
        crear("carla_x@flota.com", "DESPACHADOR");
        desactivar(ana);

        assertThat(correos("?role=DESPACHADOR"))
                .containsExactly("beto@flota.com", "carla_x@flota.com");
        assertThat(correos("?active=false")).containsExactly("ana@flota.com");
        assertThat(correos("?active=true&role=DESPACHADOR&q=BET"))
                .containsExactly("beto@flota.com");
        assertThat(correos("?q=_x")).containsExactly("carla_x@flota.com");
        assertThat(correos("?q=%25")).isEmpty();
        assertThat(correos("")).hasSize(4);
        client.get()
                .uri("/users?role=DESPACHADOR&size=1")
                .exchange()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(2)
                .jsonPath("$.items.length()")
                .isEqualTo(1);
    }

    @Test
    void cambiarRolDevuelveElRolNuevo() {
        UUID id = crear("ana@flota.com", "DESPACHADOR").user().id();

        client.put()
                .uri("/users/{id}/role", id)
                .bodyValue(Map.of("role", "SUPERVISOR"))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.role")
                .isEqualTo("SUPERVISOR");

        AppUser guardado = Objects.requireNonNull(usuarios.findById(id).block());
        assertThat(guardado.role()).isEqualTo("SUPERVISOR");
    }

    @Test
    void cambiarRolDeUsuarioInexistenteDevuelve404() {
        client.put()
                .uri("/users/{id}/role", UUID.randomUUID())
                .bodyValue(Map.of("role", "SUPERVISOR"))
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    void desactivarDosVecesDejaInactivoYResponde200() {
        UUID id = crear("ana@flota.com", "DESPACHADOR").user().id();

        for (int i = 0; i < 2; i++) {
            client.post()
                    .uri("/users/{id}/deactivate", id)
                    .exchange()
                    .expectStatus()
                    .isOk()
                    .expectBody()
                    .jsonPath("$.active")
                    .isEqualTo(false);
        }

        AppUser guardado = Objects.requireNonNull(usuarios.findById(id).block());
        assertThat(guardado.active()).isFalse();
    }

    @Test
    void reactivarSinContrasenaNuevaNoTraeTemporal() {
        UUID id = crear("ana@flota.com", "DESPACHADOR").user().id();
        desactivar(id);
        String hashAntes = hashDe(id);

        client.post()
                .uri("/users/{id}/reactivate", id)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.user.active")
                .isEqualTo(true)
                .jsonPath("$.temporaryPassword")
                .isEmpty();

        assertThat(hashDe(id)).isEqualTo(hashAntes);
    }

    @Test
    void reactivarConContrasenaNuevaCambiaElHash() {
        UUID id = crear("ana@flota.com", "DESPACHADOR").user().id();
        desactivar(id);
        String hashAntes = hashDe(id);

        client.post()
                .uri("/users/{id}/reactivate?newPassword=true", id)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.user.active")
                .isEqualTo(true)
                .jsonPath("$.temporaryPassword")
                .isNotEmpty();

        assertThat(hashDe(id)).isNotEqualTo(hashAntes).startsWith("$2");
    }

    @Test
    void listadoNuncaDevuelveMasDe200() {
        usuarios.saveAll(
                        Flux.range(0, 201)
                                .map(
                                        i ->
                                                AppUser.nuevo(
                                                        "usuario" + i + "@flota.com",
                                                        "Usuario " + i,
                                                        "hash-falso",
                                                        "SUPERVISOR")))
                .blockLast();

        client.get()
                .uri("/users?size=500")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.size")
                .isEqualTo(200)
                .jsonPath("$.items.length()")
                .isEqualTo(200)
                .jsonPath("$.total")
                .isEqualTo(201)
                .jsonPath("$.items[0].passwordHash")
                .doesNotExist();
    }

    @Test
    void desactivarAlUnicoAdminDevuelve409YSigueActivo() {
        UUID id = crear("jefa@flota.com", "ADMIN").user().id();

        client.post()
                .uri("/users/{id}/deactivate", id)
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT);

        assertThat(Objects.requireNonNull(usuarios.findById(id).block()).active()).isTrue();
    }

    @Test
    void quitarleElRolAlUnicoAdminDevuelve409() {
        UUID id = crear("jefa@flota.com", "ADMIN").user().id();

        client.put()
                .uri("/users/{id}/role", id)
                .bodyValue(Map.of("role", "SUPERVISOR"))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT);

        assertThat(Objects.requireNonNull(usuarios.findById(id).block()).role()).isEqualTo("ADMIN");
    }

    @Test
    void conDosAdminsSePuedeDesactivarUno() {
        UUID id = crear("jefa@flota.com", "ADMIN").user().id();
        crear("otra@flota.com", "ADMIN");

        client.post()
                .uri("/users/{id}/deactivate", id)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.active")
                .isEqualTo(false);
    }

    private CreatedUserResponse crear(String email, String rol) {
        CreatedUserResponse cuerpo =
                client.post()
                        .uri("/users")
                        .bodyValue(alta(email, rol))
                        .exchange()
                        .expectStatus()
                        .isCreated()
                        .expectBody(CreatedUserResponse.class)
                        .returnResult()
                        .getResponseBody();
        return Objects.requireNonNull(cuerpo);
    }

    private List<String> correos(String consulta) {
        UserPageResponse pagina =
                client.get()
                        .uri("/users" + consulta)
                        .exchange()
                        .expectStatus()
                        .isOk()
                        .expectBody(UserPageResponse.class)
                        .returnResult()
                        .getResponseBody();
        return Objects.requireNonNull(pagina).items().stream().map(UserResponse::email).toList();
    }

    private void desactivar(UUID id) {
        client.post().uri("/users/{id}/deactivate", id).exchange().expectStatus().isOk();
    }

    private String hashDe(UUID id) {
        return Objects.requireNonNull(usuarios.findById(id).block()).passwordHash();
    }

    private static Map<String, Object> alta(String email, String rol) {
        return Map.of("email", email, "fullName", "Ana Gómez", "role", rol);
    }
}
