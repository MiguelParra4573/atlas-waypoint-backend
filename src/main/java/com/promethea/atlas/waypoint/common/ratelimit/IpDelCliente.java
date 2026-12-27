package com.promethea.atlas.waypoint.common.ratelimit;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.util.List;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;

/**
 * La IP del cliente. {@code X-Forwarded-For} solo cuenta si la conexión viene de un proxy confiable
 * ({@code waypoint.rate-limit.proxies-confiables}); cualquiera puede escribir esa cabecera, y
 * creerla sin más dejaría esquivar el límite cambiando de IP a cada petición. Se recorre la
 * cabecera de derecha a izquierda y se toma la primera dirección que no es proxy.
 */
@Component
public class IpDelCliente {

    /** Lo que devuelve {@link #de} cuando la conexión no dice de dónde viene. */
    public static final String DESCONOCIDA = "desconocida";

    private final List<String> proxies;

    public IpDelCliente(RateLimitProperties propiedades) {
        this.proxies = List.copyOf(propiedades.proxiesConfiables());
    }

    public String de(ServerHttpRequest peticion) {
        InetSocketAddress remota = peticion.getRemoteAddress();
        String directa = remota == null ? DESCONOCIDA : remota.getAddress().getHostAddress();
        if (!confiable(directa)) {
            return directa;
        }
        List<String> reenviadas = peticion.getHeaders().get("X-Forwarded-For");
        if (reenviadas == null) {
            return directa;
        }
        String todas = String.join(",", reenviadas);
        String[] partes = todas.split(",", -1);
        for (int i = partes.length - 1; i >= 0; i--) {
            String ip = partes[i].trim();
            if (!ip.isEmpty() && !confiable(ip)) {
                return ip;
            }
        }
        return directa;
    }

    private boolean confiable(String ip) {
        return proxies.stream().anyMatch(red -> enRed(ip, red));
    }

    /** {@code red} es una IP o un CIDR; ambas direcciones deben ser literales, sin DNS. */
    static boolean enRed(String ip, String red) {
        try {
            String[] partes = red.trim().split("/", 2);
            byte[] a = literal(ip);
            byte[] b = literal(partes[0]);
            if (a.length != b.length) {
                return false;
            }
            int bits = partes.length == 2 ? Integer.parseInt(partes[1]) : a.length * 8;
            for (int i = 0; i < a.length && bits > 0; i++, bits -= 8) {
                int mascara = bits >= 8 ? 0xFF : (0xFF << (8 - bits)) & 0xFF;
                if ((a[i] & mascara) != (b[i] & mascara)) {
                    return false;
                }
            }
            return true;
        } catch (UnknownHostException | IllegalArgumentException e) {
            return false;
        }
    }

    private static byte[] literal(String texto) throws UnknownHostException {
        if (!texto.matches("[0-9a-fA-F:.]+")) {
            throw new UnknownHostException(texto);
        }
        return InetAddress.getByName(texto).getAddress();
    }
}
