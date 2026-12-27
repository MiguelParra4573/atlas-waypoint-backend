package com.promethea.atlas.waypoint.security.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.security.application.PasswordHasher;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.infrastructure.persistence.AppUserRepository;
import java.time.OffsetDateTime;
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
import org.springframework.http.HttpHeaders;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Último acceso y sesiones abiertas, por HTTP y con Postgres. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class SesionesControllerTests {

    private static final String CORREO = "ana@flota.com";
    private static final String CLAVE = "Secreta2026xx";

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired AppUserRepository usuarios;
    @Autowired PasswordHasher hasher;
    @Autowired DatabaseClient db;

    private UUID ana;

    @BeforeEach
    void prepararBase() {
        limpiador.limpiar();
        ana = guardar(CORREO, "DESPACHADOR");
    }

    @Test
    void entrarAnotaElUltimoAccesoYRenovarNo() {
        assertThat(leer(ana).lastLoginAt()).isNull();
        OffsetDateTime antesDeEditar = leer(ana).updatedAt();

        String cookie = entrar(CORREO, "Firefox");
        OffsetDateTime acceso = leer(ana).lastLoginAt();
        renovar(cookie).expectStatus().isOk();

        assertThat(acceso).isNotNull();
        assertThat(leer(ana).lastLoginAt()).isEqualTo(acceso);
        assertThat(leer(ana).updatedAt()).isEqualTo(antesDeEditar);
    }

    @Test
    void cadaInicioEsUnaSesionYLaRenovacionConservaElOrigen() {
        String primera = entrar(CORREO, "Firefox");
        entrar(CORREO, "Chrome" + "x".repeat(400));
        SessionResponse antes = sesiones(ana).get(1);

        renovar(primera).expectStatus().isOk();

        List<SessionResponse> despues = sesiones(ana);
        assertThat(despues).hasSize(2);
        SessionResponse renovada = despues.get(0);
        assertThat(renovada.id()).isEqualTo(antes.id());
        assertThat(renovada.userAgent()).isEqualTo("Firefox");
        assertThat(renovada.ip()).isNotBlank().isEqualTo(antes.ip());
        assertThat(renovada.startedAt()).isEqualTo(antes.startedAt());
        assertThat(renovada.lastActivityAt()).isAfter(antes.lastActivityAt());
        assertThat(renovada.expiresAt()).isAfter(OffsetDateTime.now().plusDays(6));
        assertThat(despues.get(1).userAgent()).hasSize(255).startsWith("Chrome");
    }

    @Test
    void cerrarUnaDejaLasDemas() {
        String firefox = entrar(CORREO, "Firefox");
        String chrome = entrar(CORREO, "Chrome");
        UUID deFirefox = sesiones(ana).get(1).id();

        cerrar(ana, deFirefox).expectStatus().isNoContent();

        assertThat(sesiones(ana)).extracting(SessionResponse::userAgent).containsExactly("Chrome");
        renovar(firefox).expectStatus().isUnauthorized();
        renovar(chrome).expectStatus().isOk();
        cerrar(ana, deFirefox).expectStatus().isNotFound();
    }

    @Test
    void laSesionDeOtroUsuarioDa404YSigueAbierta() {
        UUID beto = guardar("beto@flota.com", "SUPERVISOR");
        String cookie = entrar("beto@flota.com", "Safari");
        UUID deBeto = sesiones(beto).get(0).id();

        cerrar(ana, deBeto).expectStatus().isNotFound();
        cerrar(UUID.randomUUID(), deBeto).expectStatus().isNotFound();

        assertThat(sesiones(beto)).hasSize(1);
        renovar(cookie).expectStatus().isOk();
    }

    @Test
    void cerrarTodasResponde204TambienSinNinguna() {
        String cookie = entrar(CORREO, "Firefox");
        entrar(CORREO, "Chrome");

        for (int vez = 0; vez < 2; vez++) {
            client.delete()
                    .uri("/users/{id}/sessions", ana)
                    .exchange()
                    .expectStatus()
                    .isNoContent();
        }

        assertThat(sesiones(ana)).isEmpty();
        renovar(cookie).expectStatus().isUnauthorized();
    }

    @Test
    void unaSesionVencidaNoSeLista() {
        entrar(CORREO, "Firefox");
        db.sql("UPDATE refresh_token SET expires_at = now() - interval '1 minute'").then().block();

        assertThat(sesiones(ana)).isEmpty();
    }

    @Test
    void deUnUsuarioInexistenteDa404() {
        client.get()
                .uri("/users/{id}/sessions", UUID.randomUUID())
                .exchange()
                .expectStatus()
                .isNotFound();
        client.delete()
                .uri("/users/{id}/sessions", UUID.randomUUID())
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    private String entrar(String correo, String navegador) {
        EntityExchangeResult<byte[]> resultado =
                client.post()
                        .uri("/auth/login")
                        .header(HttpHeaders.USER_AGENT, navegador)
                        .bodyValue(Map.of("email", correo, "password", CLAVE))
                        .exchange()
                        .expectStatus()
                        .isOk()
                        .expectBody()
                        .returnResult();
        return Objects.requireNonNull(resultado.getResponseCookies().getFirst("refresh_token"))
                .getValue();
    }

    private WebTestClient.ResponseSpec renovar(String cookie) {
        return client.post().uri("/auth/refresh").cookie("refresh_token", cookie).exchange();
    }

    private List<SessionResponse> sesiones(UUID usuario) {
        return Objects.requireNonNull(
                client.get()
                        .uri("/users/{id}/sessions", usuario)
                        .exchange()
                        .expectStatus()
                        .isOk()
                        .expectBody(new ParameterizedTypeReference<List<SessionResponse>>() {})
                        .returnResult()
                        .getResponseBody());
    }

    private WebTestClient.ResponseSpec cerrar(UUID usuario, UUID sesion) {
        return client.delete().uri("/users/{id}/sessions/{sesion}", usuario, sesion).exchange();
    }

    private AppUser leer(UUID id) {
        return Objects.requireNonNull(usuarios.findById(id).block());
    }

    private UUID guardar(String correo, String rol) {
        String hash = Objects.requireNonNull(hasher.hash(CLAVE).block());
        AppUser guardado =
                Objects.requireNonNull(
                        usuarios.save(AppUser.nuevo(correo, "Nombre", hash, rol)).block());
        return Objects.requireNonNull(guardado.id());
    }
}
