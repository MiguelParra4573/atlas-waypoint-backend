package com.promethea.atlas.waypoint.simulator.domain;

/**
 * Cuánto ruido inyectar. Cada probabilidad es la de que en una lectura sin episodio en curso
 * empiece un episodio de ese tipo; lo que no suman las cuatro es {@link TipoDeRuido#NINGUNO}.
 *
 * @param limiteKmh velocidad que el exceso supera, la misma que vigila la regla {@code SPEEDING}
 * @param lecturasDeExceso cuántas lecturas seguidas dura un exceso de velocidad
 * @param lecturasDeParada cuántas lecturas seguidas dura una parada
 */
public record ConfiguracionDeRuido(
        double probabilidadExceso,
        double probabilidadParada,
        double probabilidadDuplicado,
        double probabilidadDesorden,
        double limiteKmh,
        int lecturasDeExceso,
        int lecturasDeParada) {

    public ConfiguracionDeRuido {
        probabilidad("probabilidadExceso", probabilidadExceso);
        probabilidad("probabilidadParada", probabilidadParada);
        probabilidad("probabilidadDuplicado", probabilidadDuplicado);
        probabilidad("probabilidadDesorden", probabilidadDesorden);
        double suma =
                probabilidadExceso
                        + probabilidadParada
                        + probabilidadDuplicado
                        + probabilidadDesorden;
        if (suma > 1) {
            throw new IllegalArgumentException(
                    "Las cuatro probabilidades suman " + suma + " y no pueden pasar de 1");
        }
        if (limiteKmh <= 0) {
            throw new IllegalArgumentException("limiteKmh debe ser mayor que 0");
        }
        if (lecturasDeExceso < 1 || lecturasDeParada < 1) {
            throw new IllegalArgumentException("Un episodio dura al menos una lectura");
        }
    }

    /** Sin ningún ruido: todas las lecturas son {@link TipoDeRuido#NINGUNO}. */
    public static ConfiguracionDeRuido sinRuido() {
        return new ConfiguracionDeRuido(0, 0, 0, 0, 90, 1, 1);
    }

    private static void probabilidad(String nombre, double valor) {
        if (valor < 0 || valor > 1) {
            throw new IllegalArgumentException(nombre + " debe estar entre 0 y 1: " + valor);
        }
    }
}
