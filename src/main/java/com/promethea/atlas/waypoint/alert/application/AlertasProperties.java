package com.promethea.atlas.waypoint.alert.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Las propiedades {@code waypoint.alertas.*} que siguen en configuración: solo el topic. Los
 * umbrales, severidades y la activación de cada regla viven desde P18 en {@code alert_rule_config}
 * ({@link ReglasDeAlerta}); los valores que {@code application.properties} conserva bajo este
 * prefijo son la semilla documentada de la migración 012 y nada los lee.
 *
 * @param topic el topic de {@code alerts.events}
 */
@ConfigurationProperties("waypoint.alertas")
public record AlertasProperties(String topic) {}
