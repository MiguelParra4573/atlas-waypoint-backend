package com.promethea.atlas.waypoint.alert.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.ResourcePropertySource;

/** {@code application.properties} enlaza topic y TTL; los umbrales ya no se leen de ahí (P18). */
class AlertasPropertiesTests {

    @Test
    void elTopicEnlaza() throws IOException {
        var fuente = new ResourcePropertySource(new ClassPathResource("application.properties"));
        AlertasProperties propiedades =
                new Binder(ConfigurationPropertySources.from(fuente))
                        .bind("waypoint.alertas", AlertasProperties.class)
                        .get();

        assertThat(propiedades.topic()).isEqualTo("alerts.events");
        assertThat(propiedades.ttlVentanas()).isEqualTo(Duration.ofHours(1));
    }
}
