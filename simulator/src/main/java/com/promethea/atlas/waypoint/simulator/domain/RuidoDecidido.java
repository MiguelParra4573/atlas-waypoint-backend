package com.promethea.atlas.waypoint.simulator.domain;

/**
 * Lo que decidió el generador para una lectura.
 *
 * @param empieza true en la primera lectura de un episodio; false si sigue uno en curso o si es
 *     {@link TipoDeRuido#NINGUNO}. Sirve para contar episodios y no lecturas.
 */
public record RuidoDecidido(TipoDeRuido tipo, boolean empieza) {}
