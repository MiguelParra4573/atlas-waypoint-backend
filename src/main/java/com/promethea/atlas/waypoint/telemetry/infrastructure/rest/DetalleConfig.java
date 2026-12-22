package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.telemetry.application.DetalleProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Registra {@code waypoint.detalle.*}, las propiedades del detalle de vehículo (P12). */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(DetalleProperties.class)
public class DetalleConfig {}
