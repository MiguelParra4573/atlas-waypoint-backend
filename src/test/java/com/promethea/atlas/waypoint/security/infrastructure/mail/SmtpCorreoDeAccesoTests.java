package com.promethea.atlas.waypoint.security.infrastructure.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.promethea.atlas.waypoint.security.application.AccesoProperties;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import reactor.test.StepVerifier;

class SmtpCorreoDeAccesoTests {

    private static final String ENLACE = "http://localhost:15373/crear-contrasena#token=abc";
    private static final AppUser ANA =
            AppUser.nuevo("ana@flota.com", "Ana Pérez", "hash", "SUPERVISOR");

    private final JavaMailSender sender = mock(JavaMailSender.class);
    private final SmtpCorreoDeAcceso correo =
            new SmtpCorreoDeAcceso(
                    sender,
                    new AccesoProperties(
                            true,
                            "no-responder@flota.com",
                            Duration.ofMinutes(30),
                            Duration.ofMinutes(2)));

    @Test
    void elCorreoLlevaElEnlaceYSuVigencia() {
        correo.restablecer(ANA, ENLACE, Duration.ofMinutes(30)).block();

        SimpleMailMessage enviado = enviado();
        assertThat(enviado.getTo()).containsExactly("ana@flota.com");
        assertThat(enviado.getFrom()).isEqualTo("no-responder@flota.com");
        assertThat(enviado.getText()).contains("Ana Pérez", ENLACE, "vence en 30 minutos");
    }

    @Test
    void laInvitacionDiceLasHoras() {
        correo.invitar(ANA, ENLACE, Duration.ofHours(72)).block();

        assertThat(enviado().getText()).contains(ENLACE, "vence en 72 horas");
    }

    @Test
    void elAvisoDeCambioNoLlevaEnlace() {
        correo.avisarCambio(ANA).block();

        assertThat(enviado().getText()).doesNotContain("http");
    }

    @Test
    void siElServidorFallaElErrorSeVe() {
        doThrow(new MailSendException("caído")).when(sender).send(any(SimpleMailMessage.class));

        StepVerifier.create(correo.avisarCambio(ANA)).verifyError(MailSendException.class);
    }

    private SimpleMailMessage enviado() {
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender).send(captor.capture());
        return captor.getValue();
    }
}
