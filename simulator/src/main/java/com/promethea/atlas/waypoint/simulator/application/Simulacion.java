package com.promethea.atlas.waypoint.simulator.application;

import com.promethea.atlas.waypoint.simulator.domain.Lectura;
import com.promethea.atlas.waypoint.simulator.domain.Paso;
import com.promethea.atlas.waypoint.simulator.domain.VehiculoSimulado;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.stereotype.Service;

/**
 * Caso de uso de P08: una corrida completa, de la carga de la flota al reporte.
 *
 * <p>Cada vehículo corre en su propio hilo virtual: mueve, publica y duerme de 2 a 5 segundos. Su
 * semilla es la de la corrida más su posición en la lista, para que cada uno tenga su propio ruido
 * y la corrida entera se repita.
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
        Contadores contadores = new Contadores();
        Instant fin = reloj.instant().plus(parametros.duracion());
        try (ExecutorService hilos = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < flota.size(); i++) {
                VehiculoEnRuta vehiculo = flota.get(i);
                long semilla = parametros.semilla() + i;
                hilos.execute(() -> mover(vehiculo, semilla, parametros, fin, contadores));
            }
        }
        return contadores.reporte();
    }

    /*
     * G-WPT-046, sin decidir: si publicar falla a mitad de la corrida, la excepción sale y ese
     * vehículo deja de publicar. Reintentar, guardar en memoria o abortar es esa decisión.
     */
    private void mover(
            VehiculoEnRuta vehiculo,
            long semilla,
            ParametrosDeCorrida parametros,
            Instant fin,
            Contadores contadores) {
        VehiculoSimulado simulado =
                new VehiculoSimulado(
                        vehiculo.vehicleId(), vehiculo.ruta(), semilla, parametros.ruido());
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
