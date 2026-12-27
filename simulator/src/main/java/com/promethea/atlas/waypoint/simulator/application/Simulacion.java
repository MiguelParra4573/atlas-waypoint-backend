package com.promethea.atlas.waypoint.simulator.application;

import com.promethea.atlas.waypoint.simulator.domain.Lectura;
import com.promethea.atlas.waypoint.simulator.domain.Paso;
import com.promethea.atlas.waypoint.simulator.domain.VehiculoSimulado;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Caso de uso de P08: una corrida completa, de la carga de la flota al reporte.
 *
 * <p>Cada vehículo corre en su propio hilo virtual: mueve, publica y duerme de 2 a 5 segundos. Su
 * semilla es la de la corrida más su posición en la lista, para que cada uno tenga su propio ruido
 * y la corrida entera se repita. Los que comparten ruta salen repartidos a lo largo de ella: el
 * primero del inicio, y no todos del mismo punto. Eso no depende del azar, así que no cambia el
 * ruido de una semilla.
 */
@Service
public class Simulacion {

    private final FuenteDeFlota fuente;
    private final PublicadorDeTelemetria publicador;
    private final Clock reloj;

    public Simulacion(FuenteDeFlota fuente, PublicadorDeTelemetria publicador, Clock reloj) {
        this.fuente = fuente;
        this.publicador = publicador;
        this.reloj = reloj;
    }

    /** El reporte al cumplirse la duración. {@link IllegalStateException} si no hay vehículos. */
    public Reporte correr(ParametrosDeCorrida parametros) {
        List<VehiculoEnRuta> flota = fuente.cargar(parametros.vehiculos());
        if (flota.isEmpty()) {
            throw new IllegalStateException("No hay vehículos para simular");
        }
        double[] salidas = salidas(flota);
        Contadores contadores = new Contadores();
        Instant fin = reloj.instant().plus(parametros.duracion());
        try (ExecutorService hilos = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < flota.size(); i++) {
                VehiculoEnRuta vehiculo = flota.get(i);
                double salida = salidas[i];
                long semilla = parametros.semilla() + i;
                hilos.execute(() -> mover(vehiculo, salida, semilla, parametros, fin, contadores));
            }
        }
        return contadores.reporte();
    }

    /** Con tres vehículos en una ruta, sus salidas son 0, 1/3 y 2/3 del circuito. */
    static double[] salidas(List<VehiculoEnRuta> flota) {
        Map<String, Long> porRuta =
                flota.stream()
                        .collect(
                                Collectors.groupingBy(
                                        vehiculo -> vehiculo.ruta().nombre(),
                                        Collectors.counting()));
        Map<String, Integer> yaSalieron = new HashMap<>();
        double[] salidas = new double[flota.size()];
        for (int i = 0; i < salidas.length; i++) {
            String ruta = flota.get(i).ruta().nombre();
            int orden = yaSalieron.merge(ruta, 1, Integer::sum) - 1;
            salidas[i] = (double) orden / porRuta.getOrDefault(ruta, 1L);
        }
        return salidas;
    }

    /*
     * G-WPT-046, sin decidir: si publicar falla a mitad de la corrida, la excepción sale y ese
     * vehículo deja de publicar. Reintentar, guardar en memoria o abortar es esa decisión.
     */
    private void mover(
            VehiculoEnRuta vehiculo,
            double salida,
            long semilla,
            ParametrosDeCorrida parametros,
            Instant fin,
            Contadores contadores) {
        VehiculoSimulado simulado =
                new VehiculoSimulado(
                        vehiculo.vehicleId(), vehiculo.ruta(), salida, semilla, parametros.ruido());
        Instant anterior = reloj.instant();
        while (reloj.instant().isBefore(fin)) {
            long espera =
                    simulado.siguienteEspera(
                            parametros.intervaloMinimo().toMillis(),
                            parametros.intervaloMaximo().toMillis());
            try {
                Thread.sleep(espera);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            Instant ahora = reloj.instant();
            Paso paso = simulado.paso(ahora, Duration.between(anterior, ahora));
            for (Lectura lectura : paso.aPublicar()) {
                publicador.publicar(lectura);
            }
            contadores.registrar(paso);
            anterior = ahora;
        }
    }
}
