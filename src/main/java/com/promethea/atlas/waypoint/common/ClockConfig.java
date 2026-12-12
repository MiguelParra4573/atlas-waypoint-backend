package com.promethea.atlas.waypoint.common;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ClockConfig {

    @Bean
    public Clock reloj() {
        return Clock.systemUTC();
    }
}
