package com.promethea.atlas.waypoint.security.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.security.application.RefreshTokenSecrets;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.Permission;
import com.promethea.atlas.waypoint.security.infrastructure.persistence.AppUserRepository;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * Contraseña temporal y restablecimiento, por HTTP y con Postgres. Para que una temporal esté
 * vencida se le atrasa el vencimiento en la base.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class ContrasenaTemporalControllerTests {

    private static final String CORREO = "ana@flota.com";
    private static final String NUEVA = "NuevaClave2026x";

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired AppUserRepository usuarios;
    @Autowired TokensDePrueba tokens;
    @Autowired DatabaseClient db;
    @Autowired RefreshTokenSecrets secretos;

    private UUID jefa;

    @BeforeEach
    void prepararBase() {
        limpiador.limpiar();
        jefa =
                Objects.requireNonNull(
                        Objects.requireNonNull(
                                        usuarios.save(
                                                        AppUser.nuevo(
                                                                "jefa@flota.com",
                                                                "Jefa",
                                                                "hash",
                                                                "ADMIN"))
                                                .block())
                                .id());
        client =
                client.mutate()
                        .defaultHeaders(
                                h ->
                                        h.setBearerAuth(
                                                tokens.deUsuario(
                                                        jefa, EnumSet.allOf(Permission.class))))
                        .build();
    }

    @Test
    void elAltaDaUnaTemporalQueVenceEn72Horas() {
        OffsetDateTime antes = OffsetDateTime.now();

        CreatedUserResponse creado = crear();

        assertThat(creado.user().temporaryPasswordExpiresAt())
                .isBetween(
                        antes.plusHours(72).minusSeconds(1),
                        OffsetDateTime.now().plusHours(72).plusSeconds(1));
        login(creado.temporaryPassword()).expectStatus().isOk();
    }

    @Test
    void vencidaResponde401ConSuCodigoSoloSiLaContrasenaEraCorrecta() {
        CreatedUserResponse creado = crear();
        vencer(creado.user().id());

        login(creado.temporaryPassword())
                .expectStatus()
                .isUnauthorized()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("TEMPORARY_PASSWORD_EXPIRED")
                .jsonPath("$.detail")
                .value(d -> assertThat(d.toString()).contains("venció"));
        login("otra-cualquiera")
                .expectStatus()
                .isUnauthorized()
                .expectBody()
                .jsonPath("$.code")
                .doesNotExist()
                .jsonPath("$.detail")
                .isEqualTo("Correo o contraseña incorrectos");
    }

    @Test
    void alElegirContrasenaPropiaSeBorraElVencimiento() {
        CreatedUserResponse creado = crear();
        String acceso = acceso(creado.temporaryPassword());

        client.post()
                .uri("/auth/password")
                .headers(h -> h.setBearerAuth(acceso))
                .bodyValue(
                        Map.of(
                                "currentPassword",
                                Objects.requireNonNull(creado.temporaryPassword()),
                                "newPassword",
                                NUEVA))
                .exchange()
                .expectStatus()
                .isNoContent();

        AppUser ana = leer(creado.user().id());
        assertThat(ana.temporaryPasswordExpiresAt()).isNull();
        assertThat(ana.mustChangePassword()).isFalse();
        login(NUEVA).expectStatus().isOk();
    }

    /** La sesión se abrió cuando la temporal aún servía. */
    @Test
    void unaVezVencidaNiSeRenuevaLaSesionNiSeCambiaLaContrasena() {
        CreatedUserResponse creado = crear();
        String temporal = Objects.requireNonNull(creado.temporaryPassword());
        String cookie = cookieDe(temporal);
        String acceso = acceso(temporal);
        String hash = leer(creado.user().id()).passwordHash();
        vencer(creado.user().id());

        client.post()
                .uri("/auth/password")
                .headers(h -> h.setBearerAuth(acceso))
                .bodyValue(Map.of("currentPassword", temporal, "newPassword", NUEVA))
                .exchange()
                .expectStatus()
                .isUnauthorized()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("TEMPORARY_PASSWORD_EXPIRED")
                .jsonPath("$.detail")
                .value(d -> assertThat(d.toString()).contains("venció"));
        client.post()
                .uri("/auth/refresh")
                .cookie("refresh_token", cookie)
                .exchange()
                .expectStatus()
                .isUnauthorized()
                .expectBody()
                .jsonPath("$.code")
                .doesNotExist();

        assertThat(leer(creado.user().id()).passwordHash()).isEqualTo(hash);
        assertThat(sesionesSinRevocar(cookie)).isZero();
    }

    @Test
    void restablecerDaOtraTemporalYCierraLasSesiones() {
        CreatedUserResponse creado = crear();
        String cookie = cookieDe(creado.temporaryPassword());
        vencer(creado.user().id());

        CreatedUserResponse nueva =
                restablecer(creado.user().id())
                        .expectStatus()
                        .isOk()
                        .expectBody(CreatedUserResponse.class)
                        .returnResult()
                        .getResponseBody();

        assertThat(nueva).isNotNull();
        assertThat(nueva.temporaryPassword()).isNotBlank().isNotEqualTo(creado.temporaryPassword());
        assertThat(nueva.user().mustChangePassword()).isTrue();
        assertThat(nueva.user().temporaryPasswordExpiresAt())
                .isAfter(OffsetDateTime.now().plus(Duration.ofHours(71)));
        client.post()
                .uri("/auth/refresh")
                .cookie("refresh_token", cookie)
                .exchange()
                .expectStatus()
                .isUnauthorized();
        login(creado.temporaryPassword()).expectStatus().isUnauthorized();
        login(nueva.temporaryPassword()).expectStatus().isOk();
    }

    @Test
    void noSeRestableceLaPropiaNiLaDeUnInactivoNiLaDeQuienNoExiste() {
        UUID ana = crear().user().id();
        String hash = leer(jefa).passwordHash();

        restablecer(jefa)
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT)
                .expectBody()
                .jsonPath("$.detail")
                .value(d -> assertThat(d.toString()).contains("tu propia contraseña"));
        client.post().uri("/users/{id}/deactivate", ana).exchange().expectStatus().isOk();
        restablecer(ana)
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT)
                .expectBody()
                .jsonPath("$.detail")
                .value(d -> assertThat(d.toString()).contains("inactivo"));
        restablecer(UUID.randomUUID()).expectStatus().isNotFound();

        assertThat(leer(jefa).passwordHash()).isEqualTo(hash);
    }

    @Test
    void reactivarConContrasenaNuevaPoneOtroVencimiento() {
        UUID ana = crear().user().id();
        vencer(ana);
        client.post().uri("/users/{id}/deactivate", ana).exchange().expectStatus().isOk();

        client.post()
                .uri("/users/{id}/reactivate?newPassword=true", ana)
                .exchange()
                .expectStatus()
                .isOk();

        assertThat(leer(ana).temporaryPasswordExpiresAt())
                .isAfter(OffsetDateTime.now().plus(Duration.ofHours(71)));
    }

    @Test
    void reactivarConContrasenaNuevaAUnActivoDa409YNoCambiaNada() {
        CreatedUserResponse creado = crear();
        String cookie = cookieDe(Objects.requireNonNull(creado.temporaryPassword()));
        String hash = leer(creado.user().id()).passwordHash();

        client.post()
                .uri("/users/{id}/reactivate?newPassword=true", creado.user().id())
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT)
                .expectBody()
                .jsonPath("$.detail")
                .value(d -> assertThat(d.toString()).contains("ya está activo"));
        client.post()
                .uri("/users/{id}/reactivate", creado.user().id())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.user.active")
                .isEqualTo(true)
                .jsonPath("$.temporaryPassword")
                .isEmpty();

        assertThat(leer(creado.user().id()).passwordHash()).isEqualTo(hash);
        assertThat(sesionesSinRevocar(cookie)).isEqualTo(1);
    }

    private CreatedUserResponse crear() {
        return Objects.requireNonNull(
                client.post()
                        .uri("/users")
                        .bodyValue(
                                Map.of("email", CORREO, "fullName", "Ana", "role", "DESPACHADOR"))
                        .exchange()
                        .expectStatus()
                        .isCreated()
                        .expectBody(CreatedUserResponse.class)
                        .returnResult()
                        .getResponseBody());
    }

    private WebTestClient.ResponseSpec restablecer(UUID id) {
        return client.post().uri("/users/{id}/reset-password", id).exchange();
    }

    private WebTestClient.ResponseSpec login(String clave) {
        return client.post()
                .uri("/auth/login")
                .bodyValue(Map.of("email", CORREO, "password", clave))
                .exchange();
    }

    private String acceso(String clave) {
        return Objects.requireNonNull(
                        login(clave)
                                .expectStatus()
                                .isOk()
                                .expectBody(AccessTokenResponse.class)
                                .returnResult()
                                .getResponseBody())
                .accessToken();
    }

    private String cookieDe(String clave) {
        EntityExchangeResult<byte[]> resultado =
                login(clave).expectStatus().isOk().expectBody().returnResult();
        return Objects.requireNonNull(resultado.getResponseCookies().getFirst("refresh_token"))
                .getValue();
    }

    /** Filas sin revocar de la sesión a la que pertenece esa cookie. */
    private long sesionesSinRevocar(String cookie) {
        return Objects.requireNonNull(
                db.sql(
                                "SELECT count(*) AS n FROM refresh_token WHERE revoked_at IS NULL"
                                        + " AND family_id = (SELECT family_id FROM refresh_token"
                                        + " WHERE token_hash = :huella)")
                        .bind("huella", secretos.huella(cookie))
                        .map(fila -> Objects.requireNonNull(fila.get("n", Long.class)))
                        .one()
                        .block());
    }

    private void vencer(UUID id) {
        db.sql(
                        "UPDATE app_user SET temporary_password_expires_at = now() - interval '1"
                                + " minute' WHERE id = :id")
                .bind("id", id)
                .then()
                .block();
    }

    private AppUser leer(UUID id) {
        return Objects.requireNonNull(usuarios.findById(id).block());
    }
}
