package com.promethea.atlas.waypoint.simulator.infrastructure.arranque;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** El reloj como bean, para que las pruebas puedan fijar la hora. */
@Configuration(proxyBeanMethods = false)
public class SimuladorConfig {

    @Bean
    public Clock reloj() {
        return Clock.systemUTC();
    }
}
