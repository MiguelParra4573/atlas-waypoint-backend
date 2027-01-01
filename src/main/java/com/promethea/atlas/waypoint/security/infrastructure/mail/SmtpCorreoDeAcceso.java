package com.promethea.atlas.waypoint.security.infrastructure.mail;

import com.promethea.atlas.waypoint.security.application.AccesoProperties;
import com.promethea.atlas.waypoint.security.application.CorreoDeAcceso;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import java.time.Duration;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/** Correos en texto plano por SMTP. El envío bloquea, así que sale del hilo reactivo. */
@Component
public class SmtpCorreoDeAcceso implements CorreoDeAcceso {

    private final JavaMailSender sender;
    private final AccesoProperties propiedades;

    public SmtpCorreoDeAcceso(JavaMailSender sender, AccesoProperties propiedades) {
        this.sender = sender;
        this.propiedades = propiedades;
    }

    @Override
    public Mono<Void> restablecer(AppUser usuario, String enlace, Duration vigencia) {
        return enviar(
                usuario,
                "Crea una contraseña nueva",
                """
                Hola, %s:

                Recibimos una solicitud para cambiar tu contraseña de Atlas Waypoint. Abre este
                enlace y escribe la nueva:

                %s

                Sirve una sola vez y vence en %s. Si pediste varios, usa el más reciente.

                Si no lo pediste, ignora este correo: tu contraseña sigue igual.
                """
                        .formatted(usuario.fullName(), enlace, texto(vigencia)));
    }

    @Override
    public Mono<Void> invitar(AppUser usuario, String enlace, Duration vigencia) {
        return enviar(
                usuario,
                "Tu cuenta de Atlas Waypoint",
                """
                Hola, %s:

                Ya tienes una cuenta en Atlas Waypoint con el correo %s. Abre este enlace y crea
                tu contraseña:

                %s

                Sirve una sola vez y vence en %s. Si se vence, pide otro en la pantalla de
                ingreso, con «¿Olvidaste tu contraseña?».
                """
                        .formatted(usuario.fullName(), usuario.email(), enlace, texto(vigencia)));
    }

    @Override
    public Mono<Void> avisarCambio(AppUser usuario) {
        return enviar(
                usuario,
                "Tu contraseña cambió",
                """
                Hola, %s:

                La contraseña de tu cuenta de Atlas Waypoint acaba de cambiar y se cerraron todas
                tus sesiones.

                Si no fuiste tú, pide otro enlace en la pantalla de ingreso, con «¿Olvidaste tu
                contraseña?», y avisa a tu administrador.
                """
                        .formatted(usuario.fullName()));
    }

    private Mono<Void> enviar(AppUser usuario, String asunto, String cuerpo) {
        return Mono.<Void>fromRunnable(
                        () -> {
                            SimpleMailMessage mensaje = new SimpleMailMessage();
                            mensaje.setFrom(propiedades.remitente());
                            mensaje.setTo(usuario.email());
                            mensaje.setSubject(asunto);
                            mensaje.setText(cuerpo);
                            sender.send(mensaje);
                        })
                .subscribeOn(Schedulers.boundedElastic());
    }

    static String texto(Duration vigencia) {
        return vigencia.toHours() >= 1
                ? cantidad(vigencia.toHours(), "hora")
                : cantidad(vigencia.toMinutes(), "minuto");
    }

    private static String cantidad(long n, String unidad) {
        return n + " " + unidad + (n == 1 ? "" : "s");
    }
}
