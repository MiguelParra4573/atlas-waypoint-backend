package com.promethea.atlas.waypoint.security.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.InvalidPasswordChangeException;
import com.promethea.atlas.waypoint.security.infrastructure.persistence.AppUserRepository;
import java.time.Duration;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

/**
 * BCrypt tarda a propósito: se calcula sin la fila bloqueada ni una transacción esperando. Se
 * comprueba bloqueando la fila desde fuera y viendo que el hash sale igual.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class ContrasenaFueraDelBloqueoTests {

    private static final String CLAVE = "Secreta2026xx";
    private static final String NUEVA = "OtraClave2026x";
    private static final Duration ESPERA = Duration.ofSeconds(10);

    @Autowired AuthService auth;
    @Autowired UserService servicio;
    @Autowired UserStore usuarios;
    @Autowired AppUserRepository repositorio;
    @Autowired DatabaseCleaner limpiador;
    @Autowired TransactionalOperator transaccion;
    @MockitoSpyBean PasswordHasher hasher;

    private UUID ana;
    private UUID jefa;

    @BeforeEach
    void prepararBase() {
        limpiador.limpiar();
        ana = guardar("ana@flota.com", "DESPACHADOR");
        jefa = guardar("jefa@flota.com", "ADMIN");
    }

    @Test
    void cambiarLaPropiaNoCalculaConLaFilaBloqueada() throws Exception {
        calculaAunqueLaFilaEsteBloqueada(auth.cambiarContrasena(ana, CLAVE, NUEVA));
    }

    @Test
    void restablecerNoCalculaConLaFilaBloqueada() throws Exception {
        calculaAunqueLaFilaEsteBloqueada(servicio.restablecerContrasena(ana, jefa));
    }

    @Test
    void reactivarNoCalculaConLaFilaBloqueada() throws Exception {
        servicio.desactivar(ana).block(ESPERA);

        calculaAunqueLaFilaEsteBloqueada(servicio.reactivar(ana, true));
    }

    /** El restablecimiento entra mientras se calcula el hash de la que la persona eligió. */
    @Test
    void siLaContrasenaCambiaMientrasSeCalculaNoSePisa() throws Exception {
        CountDownLatch calculando = new CountDownLatch(1);
        doAnswer(
                        inv -> {
                            @SuppressWarnings("unchecked")
                            Mono<String> real = (Mono<String>) inv.callRealMethod();
                            if (!NUEVA.equals(inv.getArgument(0))) {
                                return real;
                            }
                            return real.doOnSubscribe(s -> calculando.countDown())
                                    .delayElement(Duration.ofSeconds(2));
                        })
                .when(hasher)
                .hash(any());

        CompletableFuture<Void> cambio = auth.cambiarContrasena(ana, CLAVE, NUEVA).toFuture();
        assertThat(calculando.await(5, TimeUnit.SECONDS)).isTrue();
        UserWithTemporaryPassword restablecida =
                Objects.requireNonNull(
                        servicio.restablecerContrasena(ana, jefa).block(Duration.ofSeconds(1)));

        assertThat(cambio.handle((nada, error) -> error).get(ESPERA.toSeconds(), TimeUnit.SECONDS))
                .isInstanceOf(InvalidPasswordChangeException.class);
        AppUser guardada = Objects.requireNonNull(repositorio.findById(ana).block());
        assertThat(guardada.mustChangePassword()).isTrue();
        assertThat(
                        hasher.coincide(
                                        Objects.requireNonNull(restablecida.temporaryPassword()),
                                        guardada.passwordHash())
                                .block())
                .isTrue();
    }

    private void calculaAunqueLaFilaEsteBloqueada(Mono<?> operacion) throws Exception {
        CountDownLatch calculado = new CountDownLatch(1);
        doAnswer(
                        inv -> {
                            @SuppressWarnings("unchecked")
                            Mono<String> real = (Mono<String>) inv.callRealMethod();
                            return real.doOnSuccess(hash -> calculado.countDown());
                        })
                .when(hasher)
                .hash(any());
        CountDownLatch bloqueada = new CountDownLatch(1);
        Sinks.Empty<Void> soltar = Sinks.empty();
        CompletableFuture<Void> candado =
                transaccion
                        .transactional(
                                usuarios.buscarPorIdBloqueando(ana)
                                        .doOnNext(u -> bloqueada.countDown())
                                        .then(soltar.asMono()))
                        .toFuture();
        assertThat(bloqueada.await(5, TimeUnit.SECONDS)).isTrue();

        CompletableFuture<?> resultado = operacion.toFuture();
        boolean calculo = calculado.await(5, TimeUnit.SECONDS);
        boolean terminada = resultado.isDone();
        soltar.tryEmitEmpty();
        candado.get(ESPERA.toSeconds(), TimeUnit.SECONDS);
        resultado.get(ESPERA.toSeconds(), TimeUnit.SECONDS);

        assertThat(calculo).as("el hash sale con la fila bloqueada por otro").isTrue();
        assertThat(terminada).as("guardar sí espera a la fila").isFalse();
    }

    private UUID guardar(String correo, String rol) {
        String hash = Objects.requireNonNull(hasher.hash(CLAVE).block());
        AppUser guardado =
                Objects.requireNonNull(
                        repositorio.save(AppUser.nuevo(correo, "Nombre", hash, rol)).block());
        return Objects.requireNonNull(guardado.id());
    }
}
