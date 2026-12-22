package com.promethea.atlas.waypoint.alert.infrastructure.messaging;

import com.promethea.atlas.waypoint.alert.application.AlertasProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Registra las propiedades {@code waypoint.alertas.*}. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AlertasProperties.class)
public class AlertasConfig {}
