package com.promethea.atlas.waypoint.security.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.security.application.TokenIssuer;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.Permission;
import com.promethea.atlas.waypoint.security.domain.Role;
import com.promethea.atlas.waypoint.security.infrastructure.persistence.AppUserRepository;
import com.promethea.atlas.waypoint.security.infrastructure.persistence.RoleCatalogStoreAdapter;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

/** {@code GET /auth/me} por HTTP y con Postgres. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class PerfilPropioTests {

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired AppUserRepository usuarios;
    @Autowired RoleCatalogStoreAdapter roles;
    @Autowired TokensDePrueba tokens;
    @Autowired TokenIssuer emisor;

    @BeforeEach
    void limpiarBase() {
        limpiador.limpiar();
    }

    @Test
    void devuelveSoloElPerfilDelDuenoDelToken() {
        AppUser ana = guardar("ana@flota.com", "Ana Núñez", "DESPACHADOR");
        guardar("beto@flota.com", "Beto Ruiz", "ADMIN");

        Map<String, Object> cuerpo =
                Objects.requireNonNull(
                        pedir(tokenDe(ana))
                                .expectStatus()
                                .isOk()
                                .expectBody(
                                        new ParameterizedTypeReference<Map<String, Object>>() {})
                                .returnResult()
                                .getResponseBody());

        assertThat(cuerpo)
                .containsOnlyKeys(
                        "id",
                        "email",
                        "fullName",
                        "role",
                        "roleName",
                        "roleDescription",
                        "phone",
                        "jobTitle",
                        "document",
                        "lastLoginAt")
                .containsEntry("id", String.valueOf(ana.id()))
                .containsEntry("email", "ana@flota.com")
                .containsEntry("fullName", "Ana Núñez")
                .containsEntry("role", "DESPACHADOR")
                .containsEntry("roleName", "Despachador")
                .containsEntry("roleDescription", "Opera entregas y alertas")
                .containsEntry("phone", null)
                .containsEntry("jobTitle", null)
                .containsEntry("document", null)
                .containsEntry("lastLoginAt", null);
    }

    /** El token de la prueba no trae ningún permiso: basta con estar autenticado. */
    @Test
    void unRolCreadoAManoSaleConSuNombreSinPedirPermisos() {
        roles.insertar(
                        new Role(
                                "AUDITOR",
                                "Auditor interno",
                                "Revisa la operación",
                                Set.of(Permission.VER_OPERACION)))
                .block();
        AppUser ana = guardar("ana@flota.com", "Ana", "AUDITOR");

        pedir(tokens.deUsuario(Objects.requireNonNull(ana.id()), List.of()))
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.role")
                .isEqualTo("AUDITOR")
                .jsonPath("$.roleName")
                .isEqualTo("Auditor interno")
                .jsonPath("$.roleDescription")
                .isEqualTo("Revisa la operación");
    }

    @Test
    void ignoraUnIdMandadoPorElCliente() {
        AppUser ana = guardar("ana@flota.com", "Ana", "SUPERVISOR");
        AppUser beto = guardar("beto@flota.com", "Beto", "ADMIN");

        client.get()
                .uri("/auth/me?id={id}&userId={id}", beto.id(), beto.id())
                .headers(cabeceras -> cabeceras.setBearerAuth(tokenDe(ana)))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.email")
                .isEqualTo("ana@flota.com");
        client.get()
                .uri("/auth/me/{id}", beto.id())
                .headers(cabeceras -> cabeceras.setBearerAuth(tokenDe(ana)))
                .exchange()
                .expectStatus()
                .isForbidden();
    }

    @Test
    void sinTokenDa401() {
        client.mutate()
                .defaultHeaders(cabeceras -> cabeceras.remove(HttpHeaders.AUTHORIZATION))
                .build()
                .get()
                .uri("/auth/me")
                .exchange()
                .expectStatus()
                .isUnauthorized();
    }

    @Test
    void usuarioInactivoInexistenteOSinSujetoDa401() {
        AppUser ana = guardar("ana@flota.com", "Ana", "SUPERVISOR");
        String token = tokenDe(ana);
        usuarios.actualizarEstado(Objects.requireNonNull(ana.id()), false).block();

        rechazado(token);
        rechazado(tokens.deUsuario(UUID.randomUUID(), List.of()));
        rechazado(tokens.conTodos());
    }

    @Test
    void conCambioDeClaveObligatorioSigueBloqueada() {
        AppUser beto =
                Objects.requireNonNull(
                        usuarios.save(
                                        AppUser.nuevoConTemporal(
                                                "beto@flota.com", "Beto", "hash", "ADMIN"))
                                .block());

        pedir(tokenDe(beto))
                .expectStatus()
                .isForbidden()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("PASSWORD_CHANGE_REQUIRED");
    }

    /** El nombre y el correo no viajan en el JWT: se leen aquí. */
    @Test
    void elTokenNoLlevaNombreNiCorreo() {
        AppUser ana = guardar("ana@flota.com", "Ana Núñez", "SUPERVISOR");

        String carga =
                new String(
                        java.util.Base64.getUrlDecoder().decode(tokenDe(ana).split("\\.")[1]),
                        java.nio.charset.StandardCharsets.UTF_8);

        assertThat(carga).doesNotContain("ana@flota.com").doesNotContain("Ana Núñez");
    }

    private String tokenDe(AppUser usuario) {
        return emisor.emitir(usuario, Set.of()).value();
    }

    private WebTestClient.ResponseSpec pedir(String token) {
        return client.get()
                .uri("/auth/me")
                .headers(cabeceras -> cabeceras.setBearerAuth(token))
                .exchange();
    }

    private void rechazado(String token) {
        pedir(token)
                .expectStatus()
                .isUnauthorized()
                .expectHeader()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    private AppUser guardar(String email, String nombre, String rol) {
        return Objects.requireNonNull(
                usuarios.save(AppUser.nuevo(email, nombre, "hash", rol)).block());
    }
}
