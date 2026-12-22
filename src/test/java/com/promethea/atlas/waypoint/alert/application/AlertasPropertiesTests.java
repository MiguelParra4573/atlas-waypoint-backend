package com.promethea.atlas.waypoint.alert.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import java.io.IOException;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.ResourcePropertySource;

/**
 * Los umbrales y severidades de {@code application.properties} (G-WPT-034, G-WPT-035, G-WPT-006)
 * enlazan a {@link AlertasProperties}: sin ellos ninguna regla con ventana se evalúa y ningún tipo
 * crea alerta.
 */
class AlertasPropertiesTests {

    @Test
    void laConfiguracionDecidida() throws IOException {
        var fuente = new ResourcePropertySource(new ClassPathResource("application.properties"));
        AlertasProperties propiedades =
                new Binder(ConfigurationPropertySources.from(fuente))
                        .bind("waypoint.alertas", AlertasProperties.class)
                        .get();

        assertThat(propiedades.lecturasDeExceso()).isEqualTo(3);
        assertThat(propiedades.paradaMinima()).isEqualTo(Duration.ofMinutes(2));
        assertThat(propiedades.limiteGlobalKmh()).isEqualTo(90);
        assertThat(propiedades.severidades())
                .containsOnlyKeys(AlertType.values())
                .allSatisfy(
                        (tipo, severidad) -> assertThat(severidad).isEqualTo(AlertSeverity.MEDIUM));
    }
}
