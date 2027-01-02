package com.promethea.atlas.waypoint.security.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.security.application.PasswordHasher;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.Permission;
import com.promethea.atlas.waypoint.security.infrastructure.persistence.AppUserRepository;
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
import org.springframework.http.ResponseCookie;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.ExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * Login, refresh y cierre de sesión por HTTP y con Postgres. El {@code WebTestClient} inyectado ya
 * manda un token con todos los permisos; para usar el del login se pisa con {@code setBearerAuth}.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class AuthControllerTests {

    private static final String COOKIE = "refresh_token";
    private static final String EMAIL = "ana@flota.com";
    private static final String CLAVE = "secreta";

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired AppUserRepository usuarios;
    @Autowired PasswordHasher hasher;
    @Autowired DatabaseClient db;
    @Autowired TokensDePrueba tokens;

    private UUID ana;

    @BeforeEach
    void prepararBase() {
        limpiador.limpiar();
        ana = guardarAdmin(EMAIL, Objects.requireNonNull(hasher.hash(CLAVE).block()));
    }

    @Test
    void loginDevuelveElAccessYLaCookie() {
        EntityExchangeResult<String> resultado =
                client.post()
                        .uri("/auth/login")
                        .bodyValue(Map.of("email", "Ana@Flota.com", "password", CLAVE))
                        .exchange()
                        .expectStatus()
                        .isOk()
                        .expectBody(String.class)
                        .returnResult();

        ResponseCookie cookie = cookie(resultado);
        String cuerpo = Objects.requireNonNull(resultado.getResponseBody());
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.isSecure()).isTrue();
        assertThat(cookie.getSameSite()).isEqualTo("Strict");
        assertThat(cookie.getPath()).isEqualTo("/auth");
        assertThat(cookie.getMaxAge().toDays()).isEqualTo(7);
        assertThat(cuerpo).contains("\"accessToken\":\"").contains("\"expiresAt\":\"");
        assertThat(cuerpo).doesNotContain(cookie.getValue());
    }

    @Test
    void credencialesMalasDanElMismo401() {
        String claveMala = loginFallido(EMAIL, "mala");
        String correoInexistente = loginFallido("nadie@flota.com", "mala");

        assertThat(claveMala).isEqualTo(correoInexistente);
    }

    @Test
    void datosVaciosDevuelven422() {
        client.post()
                .uri("/auth/login")
                .bodyValue(Map.of("email", "", "password", ""))
                .exchange()
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.errors[*].field")
                .value(campos -> assertThat(campos.toString()).contains("email", "password"));
    }

    @Test
    void refreshEntregaOtroParDeTokens() {
        String uno = cookie(login()).getValue();

        EntityExchangeResult<AccessTokenResponse> resultado =
                refrescar(uno)
                        .expectStatus()
                        .isOk()
                        .expectBody(AccessTokenResponse.class)
                        .returnResult();

        assertThat(cookie(resultado).getValue()).isNotEqualTo(uno);
        assertThat(Objects.requireNonNull(resultado.getResponseBody()).accessToken()).isNotBlank();
    }

    @Test
    void reutilizarUnRefreshCierraLaSesion() {
        String uno = cookie(login()).getValue();
        String dos =
                cookie(refrescar(uno).expectStatus().isOk().expectBody().returnResult()).getValue();

        refrescar(uno).expectStatus().isUnauthorized();
        refrescar(dos).expectStatus().isUnauthorized();
    }

    @Test
    void cerrarSesionInvalidaElRefresh() {
        String valor = cookie(login()).getValue();

        for (int vez = 0; vez < 2; vez++) {
            ExchangeResult resultado =
                    client.post()
                            .uri("/auth/logout")
                            .cookie(COOKIE, valor)
                            .exchange()
                            .expectStatus()
                            .isOk()
                            .expectBody()
                            .returnResult();
            assertThat(cookie(resultado).getMaxAge()).isZero();
        }

        refrescar(valor).expectStatus().isUnauthorized();
    }

    @Test
    void refreshSinCookieDevuelve401() {
        client.post().uri("/auth/refresh").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void usuarioDesactivadoNoEntraNiRefresca() {
        String valor = cookie(login()).getValue();
        guardarAdmin("beto@flota.com", "hash");

        client.post().uri("/users/{id}/deactivate", ana).exchange().expectStatus().isOk();

        refrescar(valor).expectStatus().isUnauthorized();
        loginFallido(EMAIL, CLAVE);
    }

    @Test
    void unTokenViejoConservaSusPermisos() {
        EntityExchangeResult<AccessTokenResponse> sesion = login();
        String viejo = accessDe(sesion);
        UUID beto = guardarAdmin("beto@flota.com", "hash");

        client.put()
                .uri("/users/{id}/role", ana)
                .headers(
                        h ->
                                h.setBearerAuth(
                                        tokens.deUsuario(beto, EnumSet.allOf(Permission.class))))
                .bodyValue(Map.of("role", "SUPERVISOR"))
                .exchange()
                .expectStatus()
                .isOk();

        client.get()
                .uri("/users")
                .headers(cabeceras -> cabeceras.setBearerAuth(viejo))
                .exchange()
                .expectStatus()
                .isOk();

        String nuevo =
                accessDe(
                        refrescar(cookie(sesion).getValue())
                                .expectStatus()
                                .isOk()
                                .expectBody(AccessTokenResponse.class)
                                .returnResult());

        client.get()
                .uri("/users")
                .headers(cabeceras -> cabeceras.setBearerAuth(nuevo))
                .exchange()
                .expectStatus()
                .isForbidden();
    }

    @Test
    void loCreadoGuardaSuAutor() {
        String access = accessDe(login());

        client.post()
                .uri("/vehicles")
                .headers(cabeceras -> cabeceras.setBearerAuth(access))
                .bodyValue(Map.of("plate", "ABC-123", "type", "VAN", "capacityKg", 100))
                .exchange()
                .expectStatus()
                .isCreated();

        UUID autor =
                db.sql("SELECT created_by FROM vehicle")
                        .map(fila -> fila.get("created_by", UUID.class))
                        .one()
                        .block();
        assertThat(autor).isEqualTo(ana);
    }

    @Test
    void elLoginDeUnUsuarioNormalNoPideCambiarLaClave() {
        assertThat(Objects.requireNonNull(login().getResponseBody()).mustChangePassword())
                .isFalse();
    }

    @Test
    void conClaveTemporalElLoginAvisaYLasRutasProtegidasDan403() {
        guardarConTemporal("beto@flota.com");

        EntityExchangeResult<AccessTokenResponse> sesion = loginDe("beto@flota.com");

        assertThat(Objects.requireNonNull(sesion.getResponseBody()).mustChangePassword()).isTrue();
        client.get()
                .uri("/users")
                .headers(h -> h.setBearerAuth(accessDe(sesion)))
                .exchange()
                .expectStatus()
                .isForbidden()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("PASSWORD_CHANGE_REQUIRED");
    }

    @Test
    void elRefreshTambienAvisaDelCambioObligatorio() {
        guardarConTemporal("beto@flota.com");
        EntityExchangeResult<AccessTokenResponse> sesion = loginDe("beto@flota.com");

        EntityExchangeResult<AccessTokenResponse> nueva =
                refrescar(cookie(sesion).getValue())
                        .expectStatus()
                        .isOk()
                        .expectBody(AccessTokenResponse.class)
                        .returnResult();

        assertThat(Objects.requireNonNull(nueva.getResponseBody()).mustChangePassword()).isTrue();
    }

    @Test
    void cambiarLaClaveLevantaLaMarcaYRevocaLosRefreshViejos() {
        guardarConTemporal("beto@flota.com");
        EntityExchangeResult<AccessTokenResponse> sesion = loginDe("beto@flota.com");

        cambiarClave(accessDe(sesion), CLAVE, "NuevaClave2026x").expectStatus().isNoContent();

        refrescar(cookie(sesion).getValue()).expectStatus().isUnauthorized();
        client.post()
                .uri("/auth/login")
                .bodyValue(Map.of("email", "beto@flota.com", "password", CLAVE))
                .exchange()
                .expectStatus()
                .isUnauthorized();
        EntityExchangeResult<AccessTokenResponse> nueva =
                client.post()
                        .uri("/auth/login")
                        .bodyValue(Map.of("email", "beto@flota.com", "password", "NuevaClave2026x"))
                        .exchange()
                        .expectStatus()
                        .isOk()
                        .expectBody(AccessTokenResponse.class)
                        .returnResult();
        assertThat(Objects.requireNonNull(nueva.getResponseBody()).mustChangePassword()).isFalse();
        client.get()
                .uri("/users")
                .headers(h -> h.setBearerAuth(accessDe(nueva)))
                .exchange()
                .expectStatus()
                .isOk();
    }

    @Test
    void cambiarLaClaveConLaActualIncorrectaDa422EnCurrentPassword() {
        EntityExchangeResult<AccessTokenResponse> sesion = login();

        cambiarClave(accessDe(sesion), "otra", "NuevaClave2026x")
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("currentPassword");
    }

    @Test
    void cambiarLaClaveAUnaIgualALaActualDa422EnNewPassword() {
        guardarConTemporal("beto@flota.com", "TempClave2026x");
        EntityExchangeResult<AccessTokenResponse> sesion =
                client.post()
                        .uri("/auth/login")
                        .bodyValue(Map.of("email", "beto@flota.com", "password", "TempClave2026x"))
                        .exchange()
                        .expectStatus()
                        .isOk()
                        .expectBody(AccessTokenResponse.class)
                        .returnResult();

        cambiarClave(accessDe(sesion), "TempClave2026x", "TempClave2026x")
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("newPassword");
    }

    @Test
    void laPoliticaDeClaveRechazaLasDebilesConSuCampo() {
        EntityExchangeResult<AccessTokenResponse> sesion = login();

        for (String debil :
                new String[] {
                    "Corta1a", "sinmayusculas123", "SINMINUSCULAS123", "SinDigitosAquiAbc"
                }) {
            cambiarClave(accessDe(sesion), CLAVE, debil)
                    .expectStatus()
                    .isEqualTo(422)
                    .expectBody()
                    .jsonPath("$.errors[0].field")
                    .isEqualTo("newPassword");
        }
    }

    @Test
    void unaClaveDeMasDe72BytesDa422YNo500() {
        cambiarClave(accessDe(login()), CLAVE, "Aa1456" + "ñ".repeat(34))
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("newPassword");
    }

    @Test
    void cambiarLaClaveSinTokenDa401() {
        client.mutate()
                .defaultHeaders(h -> h.remove("Authorization"))
                .build()
                .post()
                .uri("/auth/password")
                .bodyValue(Map.of("currentPassword", CLAVE, "newPassword", "NuevaClave2026x"))
                .exchange()
                .expectStatus()
                .isUnauthorized();
    }

    private void guardarConTemporal(String email) {
        guardarConTemporal(email, CLAVE);
    }

    private void guardarConTemporal(String email, String clave) {
        usuarios.save(
                        AppUser.nuevoConTemporal(
                                email,
                                "Beto",
                                Objects.requireNonNull(hasher.hash(clave).block()),
                                "ADMIN"))
                .block();
    }

    private EntityExchangeResult<AccessTokenResponse> loginDe(String email) {
        return client.post()
                .uri("/auth/login")
                .bodyValue(Map.of("email", email, "password", CLAVE))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(AccessTokenResponse.class)
                .returnResult();
    }

    private WebTestClient.ResponseSpec cambiarClave(String access, String actual, String nueva) {
        return client.post()
                .uri("/auth/password")
                .headers(h -> h.setBearerAuth(access))
                .bodyValue(Map.of("currentPassword", actual, "newPassword", nueva))
                .exchange();
    }

    private UUID guardarAdmin(String email, String hash) {
        AppUser guardado =
                Objects.requireNonNull(
                        usuarios.save(AppUser.nuevo(email, "Nombre", hash, "ADMIN")).block());
        return Objects.requireNonNull(guardado.id());
    }

    private EntityExchangeResult<AccessTokenResponse> login() {
        return client.post()
                .uri("/auth/login")
                .bodyValue(Map.of("email", EMAIL, "password", CLAVE))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(AccessTokenResponse.class)
                .returnResult();
    }

    private String loginFallido(String email, String clave) {
        return Objects.requireNonNull(
                client.post()
                        .uri("/auth/login")
                        .bodyValue(Map.of("email", email, "password", clave))
                        .exchange()
                        .expectStatus()
                        .isUnauthorized()
                        .expectBody(String.class)
                        .returnResult()
                        .getResponseBody());
    }

    private WebTestClient.ResponseSpec refrescar(String valor) {
        return client.post().uri("/auth/refresh").cookie(COOKIE, valor).exchange();
    }

    private static String accessDe(EntityExchangeResult<AccessTokenResponse> resultado) {
        return Objects.requireNonNull(resultado.getResponseBody()).accessToken();
    }

    private static ResponseCookie cookie(ExchangeResult resultado) {
        return Objects.requireNonNull(resultado.getResponseCookies().getFirst(COOKIE));
    }

    /** Por defecto no hay servidor de correo: se dice a quién acudir en vez de callar. */
    @Test
    void sinCorreoConfiguradoLaRecuperacionResponde503() {
        client.post()
                .uri("/auth/password-reset")
                .bodyValue(Map.of("email", EMAIL))
                .exchange()
                .expectStatus()
                .isEqualTo(503);
    }
}
