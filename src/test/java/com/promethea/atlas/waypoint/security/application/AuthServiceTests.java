package com.promethea.atlas.waypoint.security.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.InvalidCredentialsException;
import com.promethea.atlas.waypoint.security.domain.InvalidSessionException;
import com.promethea.atlas.waypoint.security.domain.OrigenDeSesion;
import com.promethea.atlas.waypoint.security.domain.Permission;
import com.promethea.atlas.waypoint.security.domain.RefreshToken;
import com.promethea.atlas.waypoint.security.domain.TemporaryPasswordExpiredException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * El caso de uso con los puertos simulados y la hora fija. Aquí no hay transacción: que la
 * revocación sobreviva al error lo demuestra {@code AuthControllerTests} contra Postgres.
 */
class AuthServiceTests {

    private static final Instant AHORA = Instant.parse("2026-12-12T10:00:00Z");
    private static final OffsetDateTime AHORA_UTC = AHORA.atOffset(ZoneOffset.UTC);
    private static final AccessToken ACCESS =
            new AccessToken("access-fijo", AHORA_UTC.plusMinutes(15), false);

    private static final OrigenDeSesion ORIGEN = new OrigenDeSesion("10.0.0.7", "Firefox");

    private final UUID id = UUID.randomUUID();
    private final UUID familia = UUID.randomUUID();

    private UserStore usuarios;
    private RoleStore roles;
    private PasswordHasher hasher;
    private TokenIssuer emisor;
    private RefreshTokenSecrets secretos;
    private RefreshTokenStore refreshTokens;
    private AuthService service;

    @BeforeEach
    void setUp() {
        usuarios = mock(UserStore.class);
        roles = mock(RoleStore.class);
        hasher = mock(PasswordHasher.class);
        emisor = mock(TokenIssuer.class);
        secretos = mock(RefreshTokenSecrets.class);
        refreshTokens = mock(RefreshTokenStore.class);
        SecurityProperties propiedades =
                new SecurityProperties(
                        "secreto-solo-para-pruebas-de-32-caracteres-o-mas",
                        Duration.ofMinutes(15),
                        Duration.ofDays(7),
                        Duration.ofHours(72),
                        true,
                        "http://localhost:15373",
                        List.of("127.0.0.1/32"));
        service =
                new AuthService(
                        usuarios,
                        roles,
                        hasher,
                        emisor,
                        secretos,
                        refreshTokens,
                        propiedades,
                        Clock.fixed(AHORA, ZoneOffset.UTC),
                        sinTransaccion());

        when(secretos.generar()).thenReturn("token-nuevo");
        when(secretos.huella(any())).thenAnswer(inv -> "huella-" + inv.<String>getArgument(0));
        when(refreshTokens.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
        when(refreshTokens.revocarFamilia(any())).thenReturn(Mono.empty());
        when(usuarios.registrarAcceso(any(), any())).thenReturn(Mono.empty());
        when(usuarios.buscarPorIdBloqueando(id)).thenReturn(Mono.just(usuario(true)));
        when(roles.permisosDe(any())).thenReturn(Mono.just(Set.of(Permission.VER_OPERACION)));
        when(emisor.emitir(any(), any())).thenReturn(ACCESS);
    }

    @Test
    void loginDevuelveLosDosTokens() {
        when(usuarios.buscarPorEmail("ana@flota.com")).thenReturn(Mono.just(usuario(true)));
        when(hasher.coincide("secreta", "hash")).thenReturn(Mono.just(true));

        StepVerifier.create(service.iniciarSesion("Ana@Flota.com", "secreta", ORIGEN))
                .assertNext(
                        tokens -> {
                            assertThat(tokens.access()).isEqualTo(ACCESS);
                            assertThat(tokens.refreshToken()).isEqualTo("token-nuevo");
                        })
                .verifyComplete();

        RefreshToken guardado = guardado();
        assertThat(guardado.tokenHash()).isEqualTo("huella-token-nuevo");
        assertThat(guardado.userId()).isEqualTo(id);
        assertThat(guardado.expiresAt()).isEqualTo(AHORA_UTC.plusDays(7));
        assertThat(guardado.ip()).isEqualTo("10.0.0.7");
        assertThat(guardado.userAgent()).isEqualTo("Firefox");
        verify(usuarios).registrarAcceso(id, AHORA_UTC);
        verify(emisor).emitir(usuario(true), Set.of(Permission.VER_OPERACION));
    }

    @Test
    void contrasenaIncorrectaFalla() {
        when(usuarios.buscarPorEmail(any())).thenReturn(Mono.just(usuario(true)));
        when(hasher.coincide(any(), any())).thenReturn(Mono.just(false));

        StepVerifier.create(service.iniciarSesion("ana@flota.com", "mala", ORIGEN))
                .expectError(InvalidCredentialsException.class)
                .verify();

        verify(refreshTokens, never()).guardar(any());
    }

    @Test
    void correoInexistenteFallaIgualYTambienCompara() {
        when(usuarios.buscarPorEmail(any())).thenReturn(Mono.empty());
        when(hasher.coincide(any(), any())).thenReturn(Mono.just(false));

        StepVerifier.create(service.iniciarSesion("nadie@flota.com", "mala", ORIGEN))
                .expectError(InvalidCredentialsException.class)
                .verify();

        verify(hasher).coincide(any(), any());
        verify(refreshTokens, never()).guardar(any());
    }

    @Test
    void usuarioDesactivadoNoEntra() {
        entraCon(usuario(false));

        StepVerifier.create(service.iniciarSesion("ana@flota.com", "secreta", ORIGEN))
                .expectError(InvalidCredentialsException.class)
                .verify();

        verify(refreshTokens, never()).guardar(any());
    }

    @Test
    void conLaTemporalVencidaNoEntra() {
        entraCon(conTemporal(AHORA_UTC.minusSeconds(1)));

        StepVerifier.create(service.iniciarSesion("ana@flota.com", "secreta", ORIGEN))
                .expectError(TemporaryPasswordExpiredException.class)
                .verify();

        verify(refreshTokens, never()).guardar(any());
    }

    @Test
    void laTemporalVenceEnElInstanteExacto() {
        entraCon(conTemporal(AHORA_UTC));

        StepVerifier.create(service.iniciarSesion("ana@flota.com", "secreta", ORIGEN))
                .expectError(TemporaryPasswordExpiredException.class)
                .verify();
    }

    @Test
    void conLaTemporalVigenteOSinVencimientoEntra() {
        for (OffsetDateTime vence : Arrays.asList(AHORA_UTC.plusSeconds(1), null)) {
            entraCon(conTemporal(vence));

            StepVerifier.create(service.iniciarSesion("ana@flota.com", "secreta", ORIGEN))
                    .expectNextCount(1)
                    .verifyComplete();
        }
    }

    /** Que venció solo se dice a quien sabe la contraseña. */
    @Test
    void conLaContrasenaIncorrectaNoSeRevelaQueVencio() {
        entraCon(conTemporal(AHORA_UTC.minusDays(1)));
        when(hasher.coincide(any(), any())).thenReturn(Mono.just(false));

        StepVerifier.create(service.iniciarSesion("ana@flota.com", "mala", ORIGEN))
                .expectError(InvalidCredentialsException.class)
                .verify();
    }

    @Test
    void siLaContrasenaCambiaMientrasSeCompruebaNoEntra() {
        entraCon(usuario(true));
        when(usuarios.buscarPorIdBloqueando(id))
                .thenReturn(Mono.just(conHash("otro-hash", true, false, null)));

        StepVerifier.create(service.iniciarSesion("ana@flota.com", "secreta", ORIGEN))
                .expectError(InvalidCredentialsException.class)
                .verify();

        verify(refreshTokens, never()).guardar(any());
    }

    @Test
    void siLaBaseFallaNoEsUn401() {
        when(usuarios.buscarPorEmail(any()))
                .thenReturn(Mono.error(new IllegalStateException("sin conexión")));

        StepVerifier.create(service.iniciarSesion("ana@flota.com", "secreta", ORIGEN))
                .expectError(IllegalStateException.class)
                .verify();
    }

    @Test
    void refreshRotaDentroDeLaMismaFamilia() {
        RefreshToken actual = fila(null);
        when(refreshTokens.buscarPorHuella("huella-viejo")).thenReturn(Mono.just(actual));
        when(refreshTokens.marcarUsado(actual.id())).thenReturn(Mono.just(true));
        when(usuarios.buscarPorIdBloqueando(id)).thenReturn(Mono.just(usuario(true)));

        StepVerifier.create(service.refrescarSesion("viejo"))
                .assertNext(tokens -> assertThat(tokens.refreshToken()).isEqualTo("token-nuevo"))
                .verifyComplete();

        RefreshToken guardado = guardado();
        assertThat(guardado.familyId()).isEqualTo(familia);
        assertThat(guardado.tokenHash()).isEqualTo("huella-token-nuevo");
        assertThat(guardado.expiresAt()).isEqualTo(AHORA_UTC.plusDays(7));
        verify(refreshTokens, never()).revocarFamilia(any());
    }

    @Test
    void refreshDesconocidoFalla() {
        when(refreshTokens.buscarPorHuella(any())).thenReturn(Mono.empty());

        StepVerifier.create(service.refrescarSesion("inventado"))
                .expectError(InvalidSessionException.class)
                .verify();

        verify(refreshTokens, never()).guardar(any());
    }

    @Test
    void refreshYaUsadoRevocaLaFamilia() {
        when(refreshTokens.buscarPorHuella("huella-viejo"))
                .thenReturn(Mono.just(fila(AHORA_UTC.minusMinutes(1))));

        StepVerifier.create(service.refrescarSesion("viejo"))
                .expectError(InvalidSessionException.class)
                .verify();

        verify(refreshTokens).revocarFamilia(familia);
        verify(refreshTokens, never()).guardar(any());
    }

    @Test
    void siOtraPeticionSeAdelantaRevocaLaFamilia() {
        RefreshToken actual = fila(null);
        when(refreshTokens.buscarPorHuella("huella-viejo")).thenReturn(Mono.just(actual));
        when(refreshTokens.marcarUsado(actual.id())).thenReturn(Mono.just(false));

        StepVerifier.create(service.refrescarSesion("viejo"))
                .expectError(InvalidSessionException.class)
                .verify();

        verify(refreshTokens).revocarFamilia(familia);
        verify(refreshTokens, never()).guardar(any());
    }

    @Test
    void refreshDeUsuarioDesactivadoFalla() {
        RefreshToken actual = fila(null);
        when(refreshTokens.buscarPorHuella("huella-viejo")).thenReturn(Mono.just(actual));
        when(refreshTokens.marcarUsado(actual.id())).thenReturn(Mono.just(true));
        when(usuarios.buscarPorIdBloqueando(id)).thenReturn(Mono.just(usuario(false)));

        StepVerifier.create(service.refrescarSesion("viejo"))
                .expectError(InvalidSessionException.class)
                .verify();

        verify(refreshTokens).revocarFamilia(familia);
        verify(refreshTokens, never()).guardar(any());
    }

    private AppUser usuario(boolean activo) {
        return new AppUser(
                id,
                "ana@flota.com",
                "Ana",
                "hash",
                "SUPERVISOR",
                activo,
                false,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
    }

    /** Aquí no hay base: el operador deja pasar lo que recibe. */
    private static TransactionalOperator sinTransaccion() {
        TransactionalOperator operador = mock(TransactionalOperator.class);
        when(operador.transactional(ArgumentMatchers.<Mono<Object>>any()))
                .thenAnswer(inv -> inv.getArgument(0));
        return operador;
    }

    private void entraCon(AppUser usuario) {
        when(usuarios.buscarPorEmail(any())).thenReturn(Mono.just(usuario));
        when(usuarios.buscarPorIdBloqueando(id)).thenReturn(Mono.just(usuario));
        when(hasher.coincide(any(), any())).thenReturn(Mono.just(true));
    }

    private AppUser conTemporal(OffsetDateTime vence) {
        return conHash("hash", true, true, vence);
    }

    private AppUser conHash(String hash, boolean activo, boolean temporal, OffsetDateTime vence) {
        return new AppUser(
                id,
                "ana@flota.com",
                "Ana",
                hash,
                "SUPERVISOR",
                activo,
                temporal,
                null,
                null,
                null,
                null,
                vence,
                null,
                null);
    }

    /** Una fila de la familia de la prueba, vigente salvo que se diga cuándo se usó. */
    private RefreshToken fila(OffsetDateTime usadoEn) {
        return new RefreshToken(
                UUID.randomUUID(),
                id,
                familia,
                "huella-viejo",
                AHORA_UTC.plusDays(1),
                usadoEn,
                null,
                null,
                null,
                AHORA_UTC.minusDays(6));
    }

    private RefreshToken guardado() {
        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokens).guardar(captor.capture());
        return captor.getValue();
    }
}
