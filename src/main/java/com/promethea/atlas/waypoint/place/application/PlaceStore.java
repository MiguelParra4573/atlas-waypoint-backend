package com.promethea.atlas.waypoint.place.application;

import com.promethea.atlas.waypoint.place.domain.Place;
import java.util.List;
import java.util.Map;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Puerto de salida: el catálogo de lugares. */
public interface PlaceStore {

    /**
     * Las palabras por las que se busca un texto, normalizadas igual que el catálogo: sin tildes,
     * signos, conectores ni tipos de vía. Vacía si no queda nada que buscar.
     */
    Mono<List<String>> palabras(String texto);

    /** Como {@link #palabras}, para varios textos en una sola consulta y en el mismo orden. */
    Mono<List<List<String>>> palabrasDeCada(List<String> textos);

    /** Las parroquias del catálogo, cada una con sus palabras normalizadas y unidas. */
    Mono<Map<String, String>> sectores();

    /**
     * Los lugares que tienen todas las palabras, en cualquier orden y por su comienzo. Primero los
     * que empiezan igual que la búsqueda, luego por rango y parecido.
     */
    Flux<Place> conTodas(List<String> palabras, int limite);

    /** Como {@link #conTodas} pero tolerando erratas en las palabras de cuatro letras o más. */
    Flux<Place> parecidos(List<String> palabras, int limite);
}
