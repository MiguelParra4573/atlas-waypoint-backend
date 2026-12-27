package com.promethea.atlas.waypoint.common.ratelimit;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Las propiedades {@code waypoint.rate-limit.*} (G-WPT-014).
 *
 * @param activo si se aplica el límite; las pruebas lo apagan
 * @param ventana duración de la ventana fija de cada contador
 * @param loginPorIp intentos de {@code POST /auth/login} por IP y ventana
 * @param loginPorCorreo intentos de {@code POST /auth/login} por correo y ventana
 * @param streamPorUsuario aperturas de {@code GET /fleet/stream} por usuario y ventana
 * @param cambioDeContrasenaPorUsuario intentos de {@code POST /auth/password} por usuario y ventana
 * @param lugaresPorUsuario búsquedas de {@code GET /places} por usuario y ventana
 * @param proxiesConfiables IP o CIDR de los proxies de los que se acepta {@code X-Forwarded-For};
 *     vacío, nunca se confía en esa cabecera
 */
@ConfigurationProperties("waypoint.rate-limit")
public record RateLimitProperties(
        boolean activo,
        Duration ventana,
        int loginPorIp,
        int loginPorCorreo,
        int streamPorUsuario,
        int cambioDeContrasenaPorUsuario,
        int lugaresPorUsuario,
        List<String> proxiesConfiables) {}
