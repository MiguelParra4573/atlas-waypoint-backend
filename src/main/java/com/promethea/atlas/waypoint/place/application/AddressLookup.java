package com.promethea.atlas.waypoint.place.application;

import com.promethea.atlas.waypoint.place.domain.InvalidPlaceSearchException;
import com.promethea.atlas.waypoint.place.domain.Place;
import com.promethea.atlas.waypoint.place.domain.PlaceKind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Ubica direcciones escritas a mano. Nunca adivina: da una ubicación solo si un único lugar
 * coincide en calle y número, o si su nombre es exactamente el escrito y no hay otro; en lo demás
 * devuelve candidatos para que elija una persona.
 */
@Service
public class AddressLookup {

    public static final int DIRECCIONES_MAXIMAS = 500;
    public static final int LARGO_MAXIMO = 200;
    public static final int CANDIDATOS_MAXIMOS = 5;

    /**
     * Dos coincidencias a esta distancia o menos son el mismo sitio. En el catálogo, los cruces
     * repetidos por las dos calzadas de una avenida quedan casi todos a menos de 30 m y muy pocos
     * entre 50 y 150 m; los homónimos de otra parroquia, a más de un kilómetro.
     */
    static final double MISMO_SITIO_M = 50;

    /** Si la consulta llega a este tope, puede haber más y ya no se puede afirmar que es único. */
    private static final int RESULTADOS_MAXIMOS = 200;

    private static final int PALABRAS_MAXIMAS = 8;

    /** Deja conexiones libres en el grupo (diez por defecto) para el resto de peticiones. */
    private static final int A_LA_VEZ = 4;

    private static final Pattern Y = Pattern.compile("\\s+(?:y|e|&)\\s+");

    private final PlaceStore lugares;

    public AddressLookup(PlaceStore lugares) {
        this.lugares = lugares;
    }

    /**
     * Una respuesta por cada texto, en el mismo orden. Los repetidos se buscan una sola vez; uno en
     * blanco o de más de {@value #LARGO_MAXIMO} caracteres es {@code NOT_FOUND}.
     *
     * @param direcciones como máximo {@value #DIRECCIONES_MAXIMAS}
     */
    public Mono<List<AddressMatch>> buscar(List<String> direcciones) {
        if (direcciones.size() > DIRECCIONES_MAXIMAS) {
            return Mono.error(
                    () ->
                            new InvalidPlaceSearchException(
                                    "No se pueden buscar más de "
                                            + DIRECCIONES_MAXIMAS
                                            + " direcciones a la vez."));
        }
        if (direcciones.isEmpty()) {
            return Mono.just(List.of());
        }
        Map<String, String> distintas = new LinkedHashMap<>();
        direcciones.forEach(texto -> distintas.putIfAbsent(clave(texto), texto));
        return lugares.sectores()
                .flatMap(
                        sectores ->
                                Flux.fromIterable(distintas.entrySet())
                                        .flatMap(
                                                entrada ->
                                                        una(entrada.getValue(), sectores)
                                                                .map(
                                                                        hallado ->
                                                                                Map.entry(
                                                                                        entrada
                                                                                                .getKey(),
                                                                                        hallado)),
                                                A_LA_VEZ)
                                        .collectMap(Map.Entry::getKey, Map.Entry::getValue))
                .map(
                        porClave ->
                                direcciones.stream()
                                        .map(
                                                texto ->
                                                        copia(
                                                                texto,
                                                                Objects.requireNonNull(
                                                                        porClave.get(
                                                                                clave(texto)))))
                                        .toList());
    }

    private static String clave(String texto) {
        return texto.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private static AddressMatch copia(String texto, AddressMatch hallado) {
        return new AddressMatch(texto, hallado.status(), hallado.location(), hallado.candidates());
    }

    private Mono<AddressMatch> una(String texto, Map<String, String> sectores) {
        if (texto.isBlank()
                || texto.length() > LARGO_MAXIMO
                // El nulo, sobre todo, haría fallar la consulta en Postgres.
                || texto.chars()
                        .anyMatch(c -> Character.isISOControl(c) && !Character.isWhitespace(c))) {
            return Mono.just(noEncontrada(texto));
        }
        DireccionEscrita escrita = DireccionEscrita.de(texto);
        List<String> piezas = new ArrayList<>(List.of(escrita.calle(), escrita.cruce()));
        piezas.addAll(escrita.aparte());
        piezas.addAll(List.of(Y.split(escrita.calle())));
        return lugares.palabrasDeCada(piezas)
                .flatMap(
                        palabras -> {
                            int finAparte = 2 + escrita.aparte().size();
                            Zona zona =
                                    zona(palabras.subList(2, finAparte), palabras.get(1), sectores);
                            return escrita.numero() == null
                                    ? porNombre(
                                            texto,
                                            escrita,
                                            palabras.get(0),
                                            palabras.subList(finAparte, palabras.size()),
                                            zona)
                                    : porNumero(
                                            texto, escrita, palabras.get(0), palabras.get(1), zona);
                        });
    }

    /**
     * La parroquia que se escribió, y si sobra texto que no lo es. Con el cruce basta que termine
     * en una parroquia: "y Atahualpa Carcelén".
     */
    private static Zona zona(
            List<List<String>> aparte, List<String> cruce, Map<String, String> sectores) {
        List<String> nombradas = new ArrayList<>();
        boolean sobra = false;
        for (List<String> tramo : aparte) {
            String nombre = String.join(" ", tramo);
            if (sectores.containsValue(nombre)) {
                nombradas.add(nombre);
            } else if (!nombre.isEmpty()) {
                sobra = true;
            }
        }
        for (int i = 1; i < cruce.size(); i++) {
            String final_ = String.join(" ", cruce.subList(i, cruce.size()));
            if (sectores.containsValue(final_)) {
                nombradas.add(final_);
            }
        }
        return new Zona(nombradas, sobra, sectores);
    }

    /** Las parroquias escritas y las palabras de cada parroquia del catálogo. */
    private record Zona(List<String> escritas, boolean sobraTexto, Map<String, String> catalogo) {}

    // ---------- con número ----------

    private Mono<AddressMatch> porNumero(
            String texto,
            DireccionEscrita escrita,
            List<String> calle,
            List<String> cruce,
            Zona zona) {
        if (calle.isEmpty()) {
            return Mono.just(noEncontrada(texto));
        }
        List<String> conPuerta = new ArrayList<>(calle);
        conPuerta.add(escrita.puerta());
        return conTodas(conPuerta, RESULTADOS_MAXIMOS)
                .flatMap(
                        hallados -> {
                            List<Place> direcciones =
                                    hallados.stream()
                                            .filter(lugar -> lugar.kind() == PlaceKind.ADDRESS)
                                            .filter(
                                                    lugar ->
                                                            Objects.equals(
                                                                    DireccionEscrita.de(
                                                                                    lugar.name())
                                                                            .numero(),
                                                                    escrita.numero()))
                                            .toList();
                            return mismaCalle(direcciones, calle)
                                    .flatMap(
                                            coinciden ->
                                                    decidirPorNumero(
                                                            texto,
                                                            coinciden,
                                                            direcciones,
                                                            hallados.size() < RESULTADOS_MAXIMOS,
                                                            calle,
                                                            cruce,
                                                            zona));
                        });
    }

    private Mono<List<Place>> mismaCalle(List<Place> direcciones, List<String> calle) {
        if (direcciones.isEmpty()) {
            return Mono.just(List.of());
        }
        return lugares.palabrasDeCada(
                        direcciones.stream()
                                .map(lugar -> DireccionEscrita.de(lugar.name()).calle())
                                .toList())
                .map(
                        calles ->
                                IntStream.range(0, direcciones.size())
                                        .filter(i -> calles.get(i).equals(calle))
                                        .mapToObj(direcciones::get)
                                        .toList());
    }

    private Mono<AddressMatch> decidirPorNumero(
            String texto,
            List<Place> coinciden,
            List<Place> conElNumero,
            boolean completos,
            List<String> calle,
            List<String> cruce,
            Zona zona) {
        List<Place> enZona = enZona(coinciden, zona);
        if (completos && !enZona.isEmpty() && esUnSitio(enZona)) {
            return Mono.just(resuelta(texto, enZona.get(0)));
        }
        List<Place> primeros = Stream.concat(coinciden.stream(), conElNumero.stream()).toList();
        List<String> esquina = new ArrayList<>(calle);
        esquina.addAll(cruce);
        Mono<List<Place>> cruces =
                cruce.isEmpty() ? Mono.just(List.of()) : conTodas(esquina, CANDIDATOS_MAXIMOS);
        return cruces.flatMap(
                delCruce ->
                        parecidosSiNoHay(calle)
                                .map(
                                        deLaCalle ->
                                                ambigua(
                                                        texto,
                                                        Stream.of(primeros, delCruce, deLaCalle)
                                                                .flatMap(List::stream)
                                                                .toList())));
    }

    // ---------- sin número ----------

    private Mono<AddressMatch> porNombre(
            String texto,
            DireccionEscrita escrita,
            List<String> nombre,
            List<List<String>> lados,
            Zona zona) {
        return conTodas(nombre, RESULTADOS_MAXIMOS)
                .flatMap(
                        hallados -> {
                            if (hallados.isEmpty()) {
                                // Una esquina que no está: al menos se ofrece su primera calle.
                                return parecidosSiNoHay(nombre)
                                        .filter(parecidos -> !parecidos.isEmpty())
                                        .switchIfEmpty(conTodas(lados.get(0), CANDIDATOS_MAXIMOS))
                                        .map(candidatos -> ambigua(texto, candidatos));
                            }
                            return mismoNombre(hallados, nombre, ordenados(lados))
                                    .map(
                                            iguales -> {
                                                List<Place> enZona = enZona(iguales, zona);
                                                if (hallados.size() < RESULTADOS_MAXIMOS
                                                        && !zona.sobraTexto()
                                                        && !enZona.isEmpty()
                                                        && esUnSitio(enZona)
                                                        && sirve(enZona.get(0), escrita)) {
                                                    return resuelta(texto, enZona.get(0));
                                                }
                                                return ambigua(
                                                        texto,
                                                        Stream.concat(
                                                                        iguales.stream(),
                                                                        hallados.stream())
                                                                .toList());
                                            });
                        });
    }

    /** Una calle sin número no es una ubicación, y "calle Teatro" no es el teatro. */
    private static boolean sirve(Place lugar, DireccionEscrita escrita) {
        return switch (lugar.kind()) {
            case STREET -> false;
            case INTERSECTION, ADDRESS -> true;
            case POI, NEIGHBORHOOD -> !escrita.conTipoDeVia();
        };
    }

    /** Los de nombre igual al escrito; en un cruce, las dos calles pueden ir en cualquier orden. */
    private Mono<List<Place>> mismoNombre(
            List<Place> hallados, List<String> nombre, List<String> lados) {
        List<String> piezas = new ArrayList<>();
        List<Integer> cortes = new ArrayList<>();
        for (Place lugar : hallados) {
            piezas.add(lugar.name());
            if (lugar.kind() == PlaceKind.INTERSECTION) {
                piezas.addAll(List.of(Y.split(lugar.name().toLowerCase(Locale.ROOT))));
            }
            cortes.add(piezas.size());
        }
        return lugares.palabrasDeCada(piezas)
                .map(
                        palabras -> {
                            List<Place> iguales = new ArrayList<>();
                            int desde = 0;
                            for (int i = 0; i < hallados.size(); i++) {
                                List<List<String>> suyas = palabras.subList(desde, cortes.get(i));
                                desde = cortes.get(i);
                                boolean cruceAlReves =
                                        lados.size() > 1
                                                && suyas.size() > 2
                                                && ordenados(suyas.subList(1, suyas.size()))
                                                        .equals(lados);
                                if (suyas.get(0).equals(nombre) || cruceAlReves) {
                                    iguales.add(hallados.get(i));
                                }
                            }
                            return iguales;
                        });
    }

    private static List<String> ordenados(List<List<String>> lados) {
        return lados.stream().map(lado -> String.join(" ", lado)).sorted().toList();
    }

    // ---------- apoyo ----------

    private Mono<List<Place>> conTodas(List<String> palabras, int limite) {
        List<String> buscadas = buscables(palabras);
        return buscadas.isEmpty()
                ? Mono.just(List.of())
                : lugares.conTodas(buscadas, limite).collectList();
    }

    private Mono<List<Place>> parecidosSiNoHay(List<String> palabras) {
        List<String> buscadas = buscables(palabras);
        if (buscadas.isEmpty()) {
            return Mono.just(List.of());
        }
        return conTodas(buscadas, CANDIDATOS_MAXIMOS)
                .flatMap(
                        exactos ->
                                exactos.isEmpty()
                                        ? lugares.parecidos(buscadas, CANDIDATOS_MAXIMOS)
                                                .collectList()
                                        : Mono.just(exactos));
    }

    /** Como en el buscador: nada si son menos de tres letras, y como mucho ocho palabras. */
    private static List<String> buscables(List<String> palabras) {
        if (String.join(" ", palabras).length() < PlaceSearch.LARGO_MINIMO) {
            return List.of();
        }
        return palabras.stream().distinct().limit(PALABRAS_MAXIMAS).toList();
    }

    private static List<Place> enZona(List<Place> candidatos, Zona zona) {
        if (zona.escritas().isEmpty()) {
            return candidatos;
        }
        return candidatos.stream()
                .filter(lugar -> zona.escritas().contains(zona.catalogo().get(lugar.sector())))
                .toList();
    }

    private static boolean esUnSitio(List<Place> candidatos) {
        Place primero = candidatos.get(0);
        return candidatos.stream().allMatch(otro -> metros(primero, otro) <= MISMO_SITIO_M);
    }

    private static double metros(Place a, Place b) {
        double porGrado = 111_195;
        double norte = (a.lat() - b.lat()) * porGrado;
        double este = (a.lon() - b.lon()) * porGrado * Math.cos(Math.toRadians(a.lat()));
        return Math.hypot(norte, este);
    }

    private static AddressLocation ubicacion(Place lugar) {
        return new AddressLocation(lugar.lat(), lugar.lon(), lugar.name() + ", " + lugar.sector());
    }

    private static AddressMatch resuelta(String texto, Place lugar) {
        return new AddressMatch(texto, AddressMatch.Status.RESOLVED, ubicacion(lugar), List.of());
    }

    private static AddressMatch noEncontrada(String texto) {
        return new AddressMatch(texto, AddressMatch.Status.NOT_FOUND, null, List.of());
    }

    /** Sin repetir el mismo sitio; sin candidatos es que no se encontró. */
    private static AddressMatch ambigua(String texto, List<Place> enOrden) {
        Map<String, List<Place>> vistos = new HashMap<>();
        List<AddressLocation> candidatos = new ArrayList<>();
        for (Place lugar : enOrden) {
            List<Place> mismoNombre = vistos.computeIfAbsent(lugar.name(), n -> new ArrayList<>());
            if (candidatos.size() < CANDIDATOS_MAXIMOS
                    && mismoNombre.stream()
                            .noneMatch(otro -> metros(lugar, otro) <= MISMO_SITIO_M)) {
                mismoNombre.add(lugar);
                candidatos.add(ubicacion(lugar));
            }
        }
        return candidatos.isEmpty()
                ? noEncontrada(texto)
                : new AddressMatch(texto, AddressMatch.Status.AMBIGUOUS, null, candidatos);
    }
}
