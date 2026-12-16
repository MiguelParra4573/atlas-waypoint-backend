package com.promethea.atlas.waypoint.simulator.infrastructure.arranque;

import com.promethea.atlas.waypoint.simulator.application.Reporte;
import com.promethea.atlas.waypoint.simulator.application.Simulacion;
import com.promethea.atlas.waypoint.simulator.infrastructure.kafka.VerificadorDeTopic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Component;

/**
 * Arranca la corrida cuando la aplicación termina de levantar y escribe el reporte (etapas 1 y 6).
 * Una excepción detiene la aplicación con un código de salida distinto de cero: es lo que pide P08
 * cuando Kafka no responde o no hay vehículos.
 */
@Component
@ConditionalOnBooleanProperty("simulador.correr-al-arrancar")
public class SimuladorRunner implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(SimuladorRunner.class);

    private final VerificadorDeTopic verificador;
    private final Simulacion simulacion;
    private final SimuladorProperties propiedades;

    public SimuladorRunner(
            VerificadorDeTopic verificador,
            Simulacion simulacion,
            SimuladorProperties propiedades) {
        this.verificador = verificador;
        this.simulacion = simulacion;
        this.propiedades = propiedades;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        LOG.info(
                "Simulando {} vehículos durante {} con la semilla {}",
                propiedades.vehiculos(),
                propiedades.duracion(),
                propiedades.semilla());
        verificador.verificar();
        Reporte reporte = simulacion.correr(propiedades.aParametros());
        LOG.info(
                "Corrida terminada: {} publicados, {} duplicados, {} desordenados; episodios {}",
                reporte.publicados(),
                reporte.duplicados(),
                reporte.desordenados(),
                reporte.episodios());
    }
}
