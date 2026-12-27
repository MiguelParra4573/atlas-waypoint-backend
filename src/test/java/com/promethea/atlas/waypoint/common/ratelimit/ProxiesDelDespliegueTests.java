package com.promethea.atlas.waypoint.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.Reader;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.yaml.snakeyaml.Yaml;

/**
 * El compose de producción: el backend cree {@code X-Forwarded-For} de Caddy y de nadie más, y esa
 * dirección no se la puede quedar otro contenedor.
 */
class ProxiesDelDespliegueTests {

    private static final String CLIENTE = "181.198.1.20";

    @Test
    void elUnicoProxyConfiableEsLaDireccionFijaDeCaddy() throws IOException {
        Map<?, ?> compose = compose();
        String proxy =
                texto(compose, "services", "backend", "environment", "WAYPOINT_PROXIES_CONFIABLES");
        List<?> redes = (List<?>) valor(compose, "networks", "interna", "ipam", "config");
        Map<?, ?> red = (Map<?, ?>) redes.getFirst();

        assertThat(proxy)
                .isEqualTo(
                        texto(compose, "services", "caddy", "networks", "interna", "ipv4_address"));
        assertThat(IpDelCliente.enRed(proxy, texto(red, "subnet"))).isTrue();
        assertThat(IpDelCliente.enRed(proxy, texto(red, "ip_range"))).isFalse();

        IpDelCliente ips =
                new IpDelCliente(
                        new RateLimitProperties(
                                true, Duration.ofMinutes(1), 1, 1, 1, 1, 1, List.of(proxy)));
        assertThat(ips.de(peticion(proxy))).isEqualTo(CLIENTE);
        String otro = texto(red, "ip_range").replaceFirst("/.*", "");
        assertThat(ips.de(peticion(otro))).isEqualTo(otro);
    }

    private static MockServerHttpRequest peticion(String desde) {
        return MockServerHttpRequest.get("/auth/login")
                .remoteAddress(new InetSocketAddress(desde, 40000))
                .header("X-Forwarded-For", CLIENTE)
                .build();
    }

    private static Map<?, ?> compose() throws IOException {
        try (Reader lector = Files.newBufferedReader(Path.of("deploy", "compose.prod.yaml"))) {
            return new Yaml().load(lector);
        }
    }

    private static String texto(Map<?, ?> raiz, String... ruta) {
        return (String) valor(raiz, ruta);
    }

    private static Object valor(Map<?, ?> raiz, String... ruta) {
        Object actual = raiz;
        for (String clave : ruta) {
            actual = Objects.requireNonNull(((Map<?, ?>) actual).get(clave), clave);
        }
        return actual;
    }
}
