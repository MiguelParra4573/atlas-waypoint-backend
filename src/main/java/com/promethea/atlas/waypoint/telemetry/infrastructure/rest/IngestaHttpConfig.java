package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.telemetry.application.IngestaHttpProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Registra las propiedades de la ingesta por HTTP ({@code waypoint.ingesta.*}). */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(IngestaHttpProperties.class)
public class IngestaHttpConfig {}
