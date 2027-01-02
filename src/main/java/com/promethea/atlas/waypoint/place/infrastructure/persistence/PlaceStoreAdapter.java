package com.promethea.atlas.waypoint.place.infrastructure.persistence;

import com.promethea.atlas.waypoint.place.application.PlaceStore;
import com.promethea.atlas.waypoint.place.domain.Place;
import com.promethea.atlas.waypoint.place.domain.PlaceKind;
import io.r2dbc.spi.Readable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Búsqueda sobre {@code place} con el índice de trigramas ({@code ix_place_search}). Una condición
 * por palabra, para que cada una use el índice; los valores van siempre enlazados.
 */
@Component
public class PlaceStoreAdapter implements PlaceStore {

    /**
     * Parecido mínimo de trigramas para dar una palabra por buena: deja pasar "jeus" por "jesus".
     */
    private static final String UMBRAL = "0.4";

    /**
     * Sin otra palabra escrita bien que la respalde, una palabra con erratas tiene que parecerse
     * más que esto: con {@link #UMBRAL} casi cualquier texto sin sentido encuentra algo.
     */
    private static final String UMBRAL_SIN_RESPALDO = "0.5";

    /** En palabras más cortas o con números, un carácter distinto ya es otra cosa. */
    private static final int LARGO_CON_ERRATAS = 4;

    private static final String COLUMNAS =
            "SELECT id, name, kind, sector, lat, lon, min_lat, min_lon, max_lat, max_lon"
                    + " FROM place WHERE ";

    private final DatabaseClient db;
    private final TransactionalOperator transaccion;

    public PlaceStoreAdapter(DatabaseClient db, TransactionalOperator transaccion) {
        this.db = db;
        this.transaccion = transaccion;
    }

    @Override
    public Mono<List<String>> palabras(String texto) {
        return db.sql("SELECT place_normalize(:texto) AS normalizado")
                .bind("texto", texto)
                .map(fila -> Objects.requireNonNull(fila.get("normalizado", String.class)))
                .one()
                .map(PlaceStoreAdapter::separar);
    }

    @Override
    public Mono<List<List<String>>> palabrasDeCada(List<String> textos) {
        return db.sql(
                        "SELECT place_normalize(texto) AS normalizado"
                                + " FROM unnest(:textos) WITH ORDINALITY AS t (texto, orden)"
                                + " ORDER BY orden")
                .bind("textos", textos.toArray(String[]::new))
                .map(fila -> separar(PlaceStoreAdapter.texto(fila, "normalizado")))
                .all()
                .collectList();
    }

    @Override
    public Mono<Map<String, String>> sectores() {
        return db.sql(
                        "SELECT sector, place_normalize(sector) AS normalizado"
                                + " FROM (SELECT DISTINCT sector FROM place) s")
                .map(fila -> Map.entry(texto(fila, "sector"), texto(fila, "normalizado")))
                .all()
                .collectMap(Map.Entry::getKey, Map.Entry::getValue);
    }

    private static List<String> separar(String normalizado) {
        return normalizado.isEmpty() ? List.of() : List.of(normalizado.split(" "));
    }

    @Override
    public Flux<Place> conTodas(List<String> palabras, int limite) {
        Map<String, Object> valores = new HashMap<>();
        List<String> enTexto = new ArrayList<>();
        List<String> enNombre = new ArrayList<>();
        for (int i = 0; i < palabras.size(); i++) {
            valores.put("inicio" + i, "% " + escapar(palabras.get(i)) + "%");
            enTexto.add("search_text LIKE :inicio" + i);
            enNombre.add("' ' || search_name LIKE :inicio" + i);
        }
        String frase = String.join(" ", palabras);
        valores.put("frase", frase);
        valores.put("prefijo", escapar(frase) + "%");
        String sql =
                COLUMNAS
                        + String.join(" AND ", enTexto)
                        + " ORDER BY CASE WHEN search_name LIKE :prefijo THEN 0 WHEN "
                        + String.join(" AND ", enNombre)
                        + " THEN 1 ELSE 2 END, rank, similarity(search_name, :frase) DESC, name, id"
                        + " LIMIT :limite";
        return consultar(sql, valores, limite);
    }

    @Override
    public Flux<Place> parecidos(List<String> palabras, int limite) {
        Map<String, Object> valores = new HashMap<>();
        List<String> condiciones = new ArrayList<>();
        List<String> puntajes = new ArrayList<>();
        for (int i = 0; i < palabras.size(); i++) {
            String palabra = palabras.get(i);
            valores.put("inicio" + i, "% " + escapar(palabra) + "%");
            if (admiteErratas(palabra)) {
                valores.put("palabra" + i, palabra);
                condiciones.add(condicionConErratas(i, palabras.size()));
                puntajes.add("word_similarity(:palabra" + i + ", search_text)");
            } else {
                condiciones.add("search_text LIKE :inicio" + i);
            }
        }
        if (puntajes.isEmpty()) {
            return Flux.empty();
        }
        valores.put("frase", String.join(" ", palabras));
        // El rango resta poco: entre dos parecidos gana la avenida, no el pasaje.
        String sql =
                COLUMNAS
                        + String.join(" AND ", condiciones)
                        + " ORDER BY ("
                        + String.join(" + ", puntajes)
                        + ") / "
                        + puntajes.size()
                        + " - 0.05 * rank DESC, similarity(search_name, :frase) DESC, name, id"
                        + " LIMIT :limite";
        // SET LOCAL: el umbral del operador <% vale solo para esta consulta.
        return db.sql("SELECT set_config('pg_trgm.word_similarity_threshold', :umbral, true)")
                .bind("umbral", UMBRAL)
                .fetch()
                .rowsUpdated()
                .thenMany(consultar(sql, valores, limite))
                .as(transaccion::transactional);
    }

    /**
     * La palabra {@code i} empieza igual o se le parece: basta {@link #UMBRAL} si alguna de las
     * otras coincide exacta; si no, hace falta pasar de {@link #UMBRAL_SIN_RESPALDO}.
     */
    private static String condicionConErratas(int i, int total) {
        List<String> respaldos = new ArrayList<>();
        respaldos.add("word_similarity(:palabra" + i + ", search_text) > " + UMBRAL_SIN_RESPALDO);
        for (int j = 0; j < total; j++) {
            if (j != i) {
                respaldos.add("search_text LIKE :inicio" + j);
            }
        }
        return "(search_text LIKE :inicio"
                + i
                + " OR (:palabra"
                + i
                + " <% search_text AND ("
                + String.join(" OR ", respaldos)
                + ")))";
    }

    private Flux<Place> consultar(String sql, Map<String, Object> valores, int limite) {
        DatabaseClient.GenericExecuteSpec consulta = db.sql(sql).bind("limite", limite);
        for (Map.Entry<String, Object> valor : valores.entrySet()) {
            consulta = consulta.bind(valor.getKey(), valor.getValue());
        }
        return consulta.map(PlaceStoreAdapter::lugar).all();
    }

    private static boolean admiteErratas(String palabra) {
        return palabra.length() >= LARGO_CON_ERRATAS
                && palabra.chars().allMatch(Character::isLetter);
    }

    /** Los comodines de LIKE se buscan como texto. */
    static String escapar(String texto) {
        return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static Place lugar(Readable fila) {
        return new Place(
                Objects.requireNonNull(fila.get("id", UUID.class)),
                texto(fila, "name"),
                PlaceKind.valueOf(texto(fila, "kind")),
                texto(fila, "sector"),
                numero(fila, "lat"),
                numero(fila, "lon"),
                new Place.Bounds(
                        numero(fila, "min_lat"),
                        numero(fila, "min_lon"),
                        numero(fila, "max_lat"),
                        numero(fila, "max_lon")));
    }

    private static String texto(Readable fila, String columna) {
        return Objects.requireNonNull(fila.get(columna, String.class));
    }

    private static double numero(Readable fila, String columna) {
        return Objects.requireNonNull(fila.get(columna, Double.class));
    }
}
