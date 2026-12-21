package com.promethea.atlas.waypoint.simulator.domain;

import java.util.Random;

/**
 * Decide el ruido de cada lectura de un vehículo, y cuánto esperar hasta la siguiente. Con la misma
 * semilla repite la misma serie: así una prueba puede provocar cada alerta a voluntad.
 *
 * <p>No es seguro entre hilos, y no hace falta: cada vehículo tiene el suyo y lo usa solo su hilo.
 * Compartir uno entre vehículos rompería la reproducibilidad, porque el orden de los hilos cambia
 * en cada corrida.
 */
public class GeneradorDeRuido {

    private final Random azar;
    private final ConfiguracionDeRuido config;
    private TipoDeRuido enCurso = TipoDeRuido.NINGUNO;
    private int lecturasRestantes;

    public GeneradorDeRuido(long semilla, ConfiguracionDeRuido config) {
        this.azar = new Random(semilla);
        this.config = config;
    }

    /** Un exceso o una parada duran varias lecturas; un duplicado o un desorden, una sola. */
    public RuidoDecidido siguiente() {
        if (lecturasRestantes > 0) {
            lecturasRestantes--;
            return new RuidoDecidido(enCurso, false);
        }
        double tiro = azar.nextDouble();
        double acumulado = config.probabilidadExceso();
        if (tiro < acumulado) {
            return empezar(TipoDeRuido.EXCESO_DE_VELOCIDAD, config.lecturasDeExceso());
        }
        acumulado += config.probabilidadParada();
        if (tiro < acumulado) {
            return empezar(TipoDeRuido.PARADA, config.lecturasDeParada());
        }
        acumulado += config.probabilidadDuplicado();
        if (tiro < acumulado) {
            return empezar(TipoDeRuido.DUPLICADO, 1);
        }
        acumulado += config.probabilidadDesorden();
        if (tiro < acumulado) {
            return empezar(TipoDeRuido.DESORDEN, 1);
        }
        enCurso = TipoDeRuido.NINGUNO;
        return new RuidoDecidido(TipoDeRuido.NINGUNO, false);
    }

    /** Milisegundos al azar entre los dos límites, incluidos. Usa el mismo azar que el ruido. */
    public long siguienteEspera(long minimoMs, long maximoMs) {
        return azar.nextLong(minimoMs, maximoMs + 1);
    }

    private RuidoDecidido empezar(TipoDeRuido tipo, int lecturas) {
        enCurso = tipo;
        lecturasRestantes = lecturas - 1;
        return new RuidoDecidido(tipo, true);
    }
}
