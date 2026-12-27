package com.promethea.atlas.waypoint.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;

class IpDelClienteTests {

    private static IpDelCliente con(String... proxies) {
        return new IpDelCliente(
                new RateLimitProperties(
                        true, Duration.ofMinutes(1), 1, 1, 1, 1, 1, List.of(proxies)));
    }

    private static MockServerHttpRequest.BaseBuilder<?> desde(String ip) {
        return MockServerHttpRequest.get("/").remoteAddress(new InetSocketAddress(ip, 4000));
    }

    @Test
    void sinProxyConfiableIgnoraXForwardedFor() {
        var peticion = desde("203.0.113.9").header("X-Forwarded-For", "1.2.3.4").build();

        assertThat(con().de(peticion)).isEqualTo("203.0.113.9");
    }

    @Test
    void desdeUnProxyConfiableTomaLaIpDelCliente() {
        var peticion = desde("10.0.0.5").header("X-Forwarded-For", "198.51.100.7").build();

        assertThat(con("10.0.0.0/8").de(peticion)).isEqualTo("198.51.100.7");
    }

    @Test
    void ignoraLaIpFalsificadaPorElClienteYTomaLaQueVioElProxy() {
        var peticion =
                desde("10.0.0.5")
                        .header("X-Forwarded-For", "6.6.6.6, 198.51.100.7, 10.0.0.9")
                        .build();

        assertThat(con("10.0.0.0/8").de(peticion)).isEqualTo("198.51.100.7");
    }

    @Test
    void sinCabeceraUsaLaRemota() {
        assertThat(con("10.0.0.5").de(desde("10.0.0.5").build())).isEqualTo("10.0.0.5");
    }

    @Test
    void cidrYDireccionesIncompatibles() {
        assertThat(IpDelCliente.enRed("192.168.1.20", "192.168.1.0/24")).isTrue();
        assertThat(IpDelCliente.enRed("192.168.2.20", "192.168.1.0/24")).isFalse();
        assertThat(IpDelCliente.enRed("::1", "127.0.0.1")).isFalse();
        assertThat(IpDelCliente.enRed("no-es-ip", "10.0.0.0/8")).isFalse();
    }
}
