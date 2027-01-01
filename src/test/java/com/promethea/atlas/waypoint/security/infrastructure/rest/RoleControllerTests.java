package com.promethea.atlas.waypoint.security.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.Permission;
import com.promethea.atlas.waypoint.security.domain.Role;
import com.promethea.atlas.waypoint.security.infrastructure.persistence.AppUserRepository;
import com.promethea.atlas.waypoint.security.infrastructure.persistence.RoleCatalogStoreAdapter;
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
import org.springframework.test.web.reactive.server.WebTestClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class RoleControllerTests {

    @Autowired TokensDePrueba tokens;
    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired AppUserRepository usuarios;
    @Autowired RoleCatalogStoreAdapter roles;

    @BeforeEach
    void limpiarBase() {
        limpiador.limpiar();
    }

    @Test
    void permisosDevuelveLosNueve() {
        client.get()
                .uri("/permissions")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(9);
    }

    @Test
    void listadoTraeLosSembradosConTope() {
        client.get()
                .uri("/roles?size=500")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.size")
                .isEqualTo(200)
                .jsonPath("$.total")
                .isEqualTo(3)
                .jsonPath("$.items[0].code")
                .isEqualTo("ADMIN")
                .jsonPath("$.items[0].name")
                .isEqualTo("Administrador")
                .jsonPath("$.items[1].name")
                .isEqualTo("Despachador")
                .jsonPath("$.items[2].name")
                .isEqualTo("Supervisor");
    }

    @Test
    void altaDevuelve201YElRolSePuedeAsignar() {
        alta("AUDITOR", List.of("VER_OPERACION"))
                .expectStatus()
                .isCreated()
                .expectHeader()
                .valueEquals("Location", "/roles/AUDITOR")
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("AUDITOR")
                .jsonPath("$.name")
                .isEqualTo("Auditor")
                .jsonPath("$.permissions[0]")
                .isEqualTo("VER_OPERACION");

        AppUser ana = usuario("SUPERVISOR");
        client.put()
                .uri("/users/{id}/role", ana.id())
                .headers(
                        h ->
                                h.setBearerAuth(
                                        tokens.deUsuario(
                                                UUID.randomUUID(),
                                                EnumSet.allOf(Permission.class))))
                .bodyValue(Map.of("role", "AUDITOR"))
                .exchange()
                .expectStatus()
                .isOk();
    }

    @Test
    void codigoRepetidoDevuelve409SinCambiarElPrimero() {
        alta("AUDITOR", List.of("VER_OPERACION")).expectStatus().isCreated();

        alta("AUDITOR", List.of("GESTIONAR_FLOTA"))
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT)
                .expectHeader()
                .doesNotExist("Location");

        assertThat(enBase("AUDITOR").permissions()).containsExactly(Permission.VER_OPERACION);
    }

    @Test
    void permisoInexistenteDevuelve422SinCambios() {
        esperaCampoInvalido(alta("AUDITOR", List.of("VOLAR")), "permissions");
        assertThat(roles.contar().block()).isEqualTo(3);

        alta("AUDITOR", List.of("VER_OPERACION")).expectStatus().isCreated();
        esperaCampoInvalido(edicion("AUDITOR", List.of("VOLAR")), "permissions");
        assertThat(enBase("AUDITOR").permissions()).containsExactly(Permission.VER_OPERACION);
    }

    @Test
    void codigoInvalidoOSinPermisosDevuelve422() {
        esperaCampoInvalido(alta("auditor", List.of("VER_OPERACION")), "code");
        esperaCampoInvalido(alta("AUDITOR", List.of()), "permissions");
        esperaCampoInvalido(alta("A", List.of("VER_OPERACION")), "code");
        esperaCampoInvalido(alta("A".repeat(21), List.of("VER_OPERACION")), "code");
        esperaCampoInvalido(alta("AUDI-TOR", List.of("VER_OPERACION")), "code");
    }

    @Test
    void nombreVacioSinLetrasODe61CaracteresDevuelve422EnName() {
        for (String malo : new String[] {"", "   ", "123", "a".repeat(61)}) {
            altaConNombre("AUDITOR", malo, List.of("VER_OPERACION"))
                    .expectStatus()
                    .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                    .expectBody()
                    .jsonPath("$.errors.length()")
                    .isEqualTo(1)
                    .jsonPath("$.errors[0].field")
                    .isEqualTo("name");
        }
        assertThat(roles.contar().block()).isEqualTo(3);
    }

    @Test
    void faltaElNombreAlEditarDevuelve422EnName() {
        alta("AUDITOR", List.of("VER_OPERACION")).expectStatus().isCreated();

        client.put()
                .uri("/roles/{code}", "AUDITOR")
                .bodyValue(Map.of("description", "Nueva", "permissions", List.of("VER_OPERACION")))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("name");

        assertThat(enBase("AUDITOR").name()).isEqualTo("Auditor");
    }

    @Test
    void elNombreSeRecortaYAdmiteSesentaCaracteres() {
        altaConNombre("AUDITOR", "  " + "a".repeat(60) + "  ", List.of("VER_OPERACION"))
                .expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo("a".repeat(60));
    }

    @Test
    void datosVaciosDevuelven422() {
        client.post()
                .uri("/roles")
                .bodyValue(
                        Map.of(
                                "code",
                                "",
                                "name",
                                "",
                                "description",
                                "",
                                "permissions",
                                List.of("VER_OPERACION")))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[*].field")
                .value(
                        new ParameterizedTypeReference<List<String>>() {},
                        campos -> assertThat(campos).contains("code", "name", "description"));
    }

    /** Demuestra la transacción de {@code editar}: sin ella, ADMIN quedaría con un solo permiso. */
    @Test
    void quitarLaGestionAlUltimoRolDevuelve409SinCambios() {
        usuario("ADMIN");
        Role antes = enBase("ADMIN");

        edicion("ADMIN", List.of("VER_OPERACION")).expectStatus().isEqualTo(HttpStatus.CONFLICT);

        assertThat(enBase("ADMIN")).isEqualTo(antes);
        assertThat(antes.permissions()).containsExactlyInAnyOrder(Permission.values());
    }

    @Test
    void editarReemplazaLosPermisos() {
        alta("AUDITOR", List.of("VER_OPERACION")).expectStatus().isCreated();

        edicion("AUDITOR", List.of("GESTIONAR_FLOTA", "RECONOCER_ALERTAS"))
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo("Revisor")
                .jsonPath("$.description")
                .isEqualTo("Nueva");

        assertThat(enBase("AUDITOR").name()).isEqualTo("Revisor");

        assertThat(enBase("AUDITOR").permissions())
                .containsExactlyInAnyOrder(
                        Permission.GESTIONAR_FLOTA, Permission.RECONOCER_ALERTAS);
    }

    @Test
    void borrarRolDeUsuarioInactivoDevuelve409() {
        alta("AUDITOR", List.of("VER_OPERACION")).expectStatus().isCreated();
        usuarios.save(usuario("AUDITOR"))
                .flatMap(u -> usuarios.actualizarEstado(Objects.requireNonNull(u.id()), false))
                .block();

        borrado("AUDITOR").expectStatus().isEqualTo(HttpStatus.CONFLICT);

        assertThat(enBase("AUDITOR").permissions()).containsExactly(Permission.VER_OPERACION);
    }

    @Test
    void borrarRolLibreDevuelve204() {
        alta("AUDITOR", List.of("VER_OPERACION")).expectStatus().isCreated();

        borrado("AUDITOR").expectStatus().isNoContent();
        borrado("AUDITOR").expectStatus().isNotFound();
    }

    @Test
    void editarRolInexistenteDevuelve404() {
        edicion("NADIE", List.of("VER_OPERACION")).expectStatus().isNotFound();
    }

    private WebTestClient.ResponseSpec alta(String code, List<String> permisos) {
        return altaConNombre(code, "Auditor", permisos);
    }

    private WebTestClient.ResponseSpec altaConNombre(
            String code, String nombre, List<String> permisos) {
        return client.post()
                .uri("/roles")
                .bodyValue(
                        Map.of(
                                "code",
                                code,
                                "name",
                                nombre,
                                "description",
                                "Audita",
                                "permissions",
                                permisos))
                .exchange();
    }

    private WebTestClient.ResponseSpec edicion(String code, List<String> permisos) {
        return client.put()
                .uri("/roles/{code}", code)
                .bodyValue(
                        Map.of("name", "Revisor", "description", "Nueva", "permissions", permisos))
                .exchange();
    }

    private WebTestClient.ResponseSpec borrado(String code) {
        return client.delete().uri("/roles/{code}", code).exchange();
    }

    private static void esperaCampoInvalido(WebTestClient.ResponseSpec respuesta, String campo) {
        respuesta
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody(String.class)
                .value(cuerpo -> assertThat(cuerpo).contains("\"field\":\"" + campo + "\""));
    }

    private AppUser usuario(String rol) {
        return Objects.requireNonNull(
                usuarios.save(AppUser.nuevo("ana@flota.com", "Ana", "hash", rol)).block());
    }

    private Role enBase(String code) {
        return Objects.requireNonNull(roles.buscarPorCodigo(code).block());
    }
}
