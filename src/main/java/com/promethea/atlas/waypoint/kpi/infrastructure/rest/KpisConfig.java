package com.promethea.atlas.waypoint.kpi.infrastructure.rest;

import com.promethea.atlas.waypoint.kpi.application.KpisProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Registra las propiedades {@code waypoint.kpis.*}. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(KpisProperties.class)
public class KpisConfig {}
