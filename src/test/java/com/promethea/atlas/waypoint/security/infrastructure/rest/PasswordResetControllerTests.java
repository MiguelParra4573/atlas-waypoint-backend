package com.promethea.atlas.waypoint.security.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.security.application.CorreoDeAcceso;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.Permission;
import com.promethea.atlas.waypoint.security.infrastructure.persistence.AppUserRepository;
import java.time.Duration;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatusCode;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Recuperación por correo de punta a punta, con un buzón en memoria en lugar del SMTP. */
@Import({TestcontainersConfiguration.class, PasswordResetControllerTests.Buzon.class})
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "waypoint.acceso.correo-activo=true")
@AutoConfigureWebTestClient
class PasswordResetControllerTests {

    private static final String EMAIL = "ana@flota.com";
    private static final String ANTERIOR = "ClaveAnterior2026";
    private static final String NUEVA = "ClaveNueva2027";

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired AppUserRepository usuarios;
    @Autowired DatabaseClient base;
    @Autowired TokensDePrueba tokens;
    @Autowired BuzonDePrueba buzon;

    private UUID id = UUID.randomUUID();

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        buzon.vaciar();
        id = crear(EMAIL);
    }

    @Test
    void elEnlaceGuardaLaContrasenaCierraLasSesionesYAvisa() {
        String cookie = iniciarSesion(ANTERIOR);
        String token = pedirEnlace();

        confirmar(token, NUEVA).expectStatus().isNoContent();

        login(ANTERIOR).expectStatus().isUnauthorized();
        login(NUEVA).expectStatus().isOk();
        client.post()
                .uri("/auth/refresh")
                .cookie("refresh_token", cookie)
                .exchange()
                .expectStatus()
                .isUnauthorized();
        assertThat(guardado().mustChangePassword()).isFalse();
        assertThat(buzon.tipos()).containsExactly("restablecer", "cambio");
        assertThat(acciones()).containsExactly("SOLICITAR_RECUPERACION", "RECUPERAR_CONTRASENA");
        // La solicitud va sin autor: cualquiera puede escribir el correo de otro.
        assertThat(
                        base.sql("SELECT action FROM audit_log WHERE actor_id = :id")
                                .bind("id", id)
                                .mapValue(String.class)
                                .all()
                                .collectList()
                                .block())
                .containsExactly("RECUPERAR_CONTRASENA");
    }

    @Test
    void elEnlaceSirveUnaSolaVez() {
        String token = pedirEnlace();
        confirmar(token, NUEVA).expectStatus().isNoContent();

        rechazado(token, "OtraClave2027");

        login(NUEVA).expectStatus().isOk();
    }

    @Test
    void dosUsosALaVezSoloGuardanUno() {
        String token = pedirEnlace();

        List<HttpStatusCode> estados =
                Objects.requireNonNull(
                        Flux.just("ClaveUno20271", "ClaveDos20272")
                                .flatMap(
                                        clave ->
                                                Mono.fromCallable(
                                                                () ->
                                                                        confirmar(token, clave)
                                                                                .returnResult(
                                                                                        Void.class)
                                                                                .getStatus())
                                                        .subscribeOn(
                                                                reactor.core.scheduler.Schedulers
                                                                        .boundedElastic()))
                                .collectList()
                                .block());

        assertThat(estados).extracting(HttpStatusCode::value).containsExactlyInAnyOrder(204, 422);
    }

    @Test
    void respondeLoMismoSinCuentaOInactivaYNoEnviaNada() {
        UUID inactivo = crear("baja@flota.com");
        ejecutar("UPDATE app_user SET active = false WHERE id = '" + inactivo + "'");

        solicitar("nadie@flota.com");
        solicitar("baja@flota.com");
        // El de Ana sale por el mismo camino y después: cuando llega, los otros ya se atendieron.
        pedirEnlace();

        assertThat(buzon.correos()).extracting(Correo::para).containsExactly(EMAIL);
    }

    @Test
    void unaSegundaSolicitudSeguidaNoEnviaOtroCorreoNiAnulaElPrimero() throws Exception {
        String token = pedirEnlace();

        solicitar(EMAIL);
        Thread.sleep(500);

        assertThat(buzon.tipos()).containsExactly("restablecer");
        confirmar(token, NUEVA).expectStatus().isNoContent();
    }

    @Test
    void pedirOtroPasadaLaEsperaAnulaElAnterior() {
        String primero = pedirEnlace();
        ejecutar("UPDATE access_link SET created_at = created_at - interval '3 minutes'");
        buzon.vaciar();
        String segundo = pedirEnlace();

        rechazado(primero, NUEVA);
        confirmar(segundo, NUEVA).expectStatus().isNoContent();
    }

    @Test
    void vencidoNoSirve() {
        String token = pedirEnlace();
        ejecutar("UPDATE access_link SET expires_at = now() - interval '1 second'");

        rechazado(token, NUEVA);
        login(ANTERIOR).expectStatus().isOk();
    }

    @Test
    void siCambiaElCorreoElEnlaceEnviadoAlAnteriorDejaDeServir() {
        String token = pedirEnlace();
        ejecutar("UPDATE app_user SET email = 'otra@flota.com' WHERE id = '" + id + "'");

        rechazado(token, NUEVA);
    }

    @Test
    void siUnAdministradorRestableceLaContrasenaElEnlaceDejaDeServir() {
        String token = pedirEnlace();
        comoAdministrador()
                .post()
                .uri("/users/{id}/reset-password", id)
                .exchange()
                .expectStatus()
                .isOk();

        rechazado(token, NUEVA);
    }

    @Test
    void desactivadoDespuesDePedirloNoSirve() {
        String token = pedirEnlace();
        ejecutar("UPDATE app_user SET active = false WHERE id = '" + id + "'");

        rechazado(token, NUEVA);
    }

    @Test
    void laContrasenaDebilSeRechazaYElEnlaceSigueSirviendo() {
        String token = pedirEnlace();

        confirmar(token, "corta").expectStatus().isEqualTo(422);
        // 40 caracteres, pero 74 bytes: BCrypt admite 72.
        confirmar(token, "Aa1456" + "ñ".repeat(34))
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("newPassword");

        confirmar(token, NUEVA).expectStatus().isNoContent();
    }

    @Test
    void elSecretoNoSeGuarda() {
        String token = pedirEnlace();

        assertThat(
                        base.sql("SELECT token_hash FROM access_link")
                                .mapValue(String.class)
                                .one()
                                .block())
                .hasSize(64)
                .isNotEqualTo(token);
    }

    @Test
    void elUsuarioNuevoRecibeUnaInvitacionYCreaSuContrasena() {
        CreatedUserResponse creado = alta("nuevo@flota.com");

        assertThat(creado.temporaryPassword()).isNull();
        assertThat(buzon.tipos()).containsExactly("invitar");
        confirmar(buzon.ultimoToken(), NUEVA).expectStatus().isNoContent();
        entrar("nuevo@flota.com", NUEVA).expectStatus().isOk();
    }

    @Test
    void siLaInvitacionNoSaleElAltaEntregaLaTemporal() {
        buzon.fallar();

        CreatedUserResponse creado = alta("nuevo@flota.com");

        entrar("nuevo@flota.com", Objects.requireNonNull(creado.temporaryPassword()))
                .expectStatus()
                .isOk();
    }

    private UUID crear(String email) {
        String hash = Objects.requireNonNull(new BCryptPasswordEncoder(4).encode(ANTERIOR));
        AppUser guardado =
                usuarios.save(AppUser.nuevo(email, "Ana Pérez", hash, "DESPACHADOR")).block();
        return Objects.requireNonNull(Objects.requireNonNull(guardado).id());
    }

    private AppUser guardado() {
        return Objects.requireNonNull(usuarios.findById(id).block());
    }

    private void solicitar(String email) {
        client.post()
                .uri("/auth/password-reset")
                .bodyValue(Map.of("email", email))
                .exchange()
                .expectStatus()
                .isAccepted()
                .expectBody()
                .isEmpty();
    }

    private String pedirEnlace() {
        solicitar(EMAIL);
        await().atMost(Duration.ofSeconds(10)).until(() -> !buzon.correos().isEmpty());
        return buzon.ultimoToken();
    }

    private WebTestClient.ResponseSpec confirmar(String token, String nueva) {
        return client.post()
                .uri("/auth/password-reset/confirm")
                .bodyValue(Map.of("token", token, "newPassword", nueva))
                .exchange();
    }

    private void rechazado(String token, String nueva) {
        confirmar(token, nueva)
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("token");
    }

    private WebTestClient.ResponseSpec login(String clave) {
        return entrar(EMAIL, clave);
    }

    private WebTestClient.ResponseSpec entrar(String email, String clave) {
        return client.post()
                .uri("/auth/login")
                .bodyValue(Map.of("email", email, "password", clave))
                .exchange();
    }

    private String iniciarSesion(String clave) {
        return Objects.requireNonNull(
                        login(clave)
                                .expectStatus()
                                .isOk()
                                .returnResult(Void.class)
                                .getResponseCookies()
                                .getFirst("refresh_token"))
                .getValue();
    }

    private WebTestClient comoAdministrador() {
        return client.mutate()
                .defaultHeaders(
                        h ->
                                h.setBearerAuth(
                                        tokens.deUsuario(
                                                UUID.randomUUID(),
                                                EnumSet.allOf(Permission.class))))
                .build();
    }

    private CreatedUserResponse alta(String email) {
        return Objects.requireNonNull(
                comoAdministrador()
                        .post()
                        .uri("/users")
                        .bodyValue(
                                Map.of("email", email, "fullName", "Nuevo", "role", "SUPERVISOR"))
                        .exchange()
                        .expectStatus()
                        .isCreated()
                        .expectBody(CreatedUserResponse.class)
                        .returnResult()
                        .getResponseBody());
    }

    private List<String> acciones() {
        return Objects.requireNonNull(
                base.sql("SELECT action FROM audit_log WHERE entity_id = :id ORDER BY at")
                        .bind("id", id)
                        .mapValue(String.class)
                        .all()
                        .collectList()
                        .block());
    }

    private void ejecutar(String sql) {
        base.sql(sql).fetch().rowsUpdated().block();
    }

    record Correo(String tipo, String para, String enlace) {}

    static class BuzonDePrueba implements CorreoDeAcceso {

        private final List<Correo> correos = new CopyOnWriteArrayList<>();
        private volatile boolean falla;

        @Override
        public Mono<Void> restablecer(AppUser usuario, String enlace, Duration vigencia) {
            return recibir("restablecer", usuario, enlace);
        }

        @Override
        public Mono<Void> invitar(AppUser usuario, String enlace, Duration vigencia) {
            return recibir("invitar", usuario, enlace);
        }

        @Override
        public Mono<Void> avisarCambio(AppUser usuario) {
            return recibir("cambio", usuario, "");
        }

        private Mono<Void> recibir(String tipo, AppUser usuario, String enlace) {
            return Mono.fromRunnable(
                    () -> {
                        if (falla) {
                            throw new IllegalStateException("servidor de correo caído");
                        }
                        correos.add(new Correo(tipo, usuario.email(), enlace));
                    });
        }

        List<Correo> correos() {
            return List.copyOf(correos);
        }

        List<String> tipos() {
            return correos.stream().map(Correo::tipo).toList();
        }

        String ultimoToken() {
            return correos.getLast().enlace().split("#token=", -1)[1];
        }

        void fallar() {
            falla = true;
        }

        void vaciar() {
            correos.clear();
            falla = false;
        }
    }

    @TestConfiguration
    static class Buzon {
        @Bean
        @Primary
        BuzonDePrueba buzonDePrueba() {
            return new BuzonDePrueba();
        }
    }
}
