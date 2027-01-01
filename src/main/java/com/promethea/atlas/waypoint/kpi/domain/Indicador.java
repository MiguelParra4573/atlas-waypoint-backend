package com.promethea.atlas.waypoint.kpi.domain;

import java.util.Arrays;

/**
 * El catálogo cerrado de indicadores de la torre: uno nuevo se programa, no se configura. Los dos
 * primeros los cuenta el navegador con lo que recibe en vivo; los demás salen de {@code GET /kpis}.
 */
public enum Indicador {
    /** Porcentaje de la flota operativa que reporta. */
    VEHICULOS_CON_SENAL(100),
    ALERTAS_SIN_RECONOCER(100_000),
    ENTREGAS_A_TIEMPO(100),
    UTILIZACION(100),
    KM_RECORRIDOS(1_000_000),
    /** En minutos, sumados en toda la flota. */
    TIEMPO_DETENIDO(1_000_000),
    ENTREGAS_ATRASADAS(100_000),
    EXCESOS_DE_VELOCIDAD(100_000),
    SALIDAS_DE_ZONA(100_000),
    /** En minutos, promedio entre que una alerta se abre y alguien la reconoce. */
    TIEMPO_DE_RECONOCIMIENTO(1_000_000);

    private final double metaMaxima;

    Indicador(double metaMaxima) {
        this.metaMaxima = metaMaxima;
    }

    boolean admite(double meta) {
        return meta >= 0 && meta <= metaMaxima;
    }

    double metaMaxima() {
        return metaMaxima;
    }

    /** El indicador de ese código; uno que no está en el catálogo es un dato inválido. */
    public static Indicador desdeCodigo(String codigo) {
        return Arrays.stream(values())
                .filter(i -> i.name().equals(codigo))
                .findFirst()
                .orElseThrow(
                        () ->
                                new IndicadoresInvalidosException(
                                        "No existe el indicador " + codigo));
    }
}
