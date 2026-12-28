package com.promethea.atlas.waypoint.place.application;

import com.promethea.atlas.waypoint.place.domain.InvalidPlaceSearchException;
import com.promethea.atlas.waypoint.place.domain.Place;
import java.util.List;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Busca lugares por nombre. Las coincidencias exactas mandan: las erratas solo se toleran cuando no
 * hay ninguna, para no mezclar lo que se escribió bien con lo que se parece.
 */
@Service
public class PlaceSearch {

    public static final int LARGO_MINIMO = 3;
    public static final int LARGO_MAXIMO = 100;
    public static final int LIMITE_MAXIMO = 20;

    /** Cada palabra es una condición más en la consulta; con ocho sobra para una dirección. */
    private static final int PALABRAS_MAXIMAS = 8;

    private final PlaceStore lugares;

    public PlaceSearch(PlaceStore lugares) {
        this.lugares = lugares;
    }

    /**
     * Los lugares que mejor coinciden; vacío si no hay o si no queda nada que buscar.
     *
     * @param limite cuántos devolver; se ajusta a 1..{@value #LIMITE_MAXIMO}
     */
    public Mono<List<Place>> buscar(String texto, int limite) {
        String buscado = texto.strip();
        if (buscado.length() < LARGO_MINIMO) {
            return Mono.error(
                    () ->
                            new InvalidPlaceSearchException(
                                    "Escribe al menos " + LARGO_MINIMO + " letras."));
        }
        if (buscado.length() > LARGO_MAXIMO) {
            return Mono.error(
                    () ->
                            new InvalidPlaceSearchException(
                                    "La búsqueda no puede pasar de "
                                            + LARGO_MAXIMO
                                            + " caracteres."));
        }
        // Un carácter de control (el nulo, sobre todo) haría fallar la consulta en Postgres.
        if (buscado.chars().anyMatch(Character::isISOControl)) {
            return Mono.error(
                    () -> new InvalidPlaceSearchException("El texto de búsqueda no es válido."));
        }
        int tope = Math.clamp(limite, 1, LIMITE_MAXIMO);
        return lugares.palabras(buscado)
                .map(palabras -> palabras.stream().distinct().limit(PALABRAS_MAXIMAS).toList())
                .flatMap(
                        palabras ->
                                palabras.isEmpty()
                                        ? Mono.just(List.<Place>of())
                                        : conTolerancia(palabras, tope));
    }

    private Mono<List<Place>> conTolerancia(List<String> palabras, int limite) {
        return lugares.conTodas(palabras, limite)
                .collectList()
                .flatMap(
                        exactos ->
                                exactos.isEmpty()
                                        ? lugares.parecidos(palabras, limite).collectList()
                                        : Mono.just(exactos));
    }
}
