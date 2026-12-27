package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Un {@link ReglasDeAlerta} en memoria para las pruebas de las reglas, sin base de datos. */
final class ReglasDePrueba {

    private ReglasDePrueba() {}

    /** Las reglas dadas; los tipos que falten usan los valores sembrados. */
    static ReglasDeAlerta con(ReglaDeAlerta... reglas) {
        return new ReglasDeAlerta(
                new ReglaDeAlertaStore() {
                    @Override
                    public Flux<ReglaDeAlerta> listar() {
                        return Flux.fromArray(reglas);
                    }

                    @Override
                    public Mono<ReglaDeAlerta> guardar(ReglaDeAlerta regla) {
                        return Mono.just(regla);
                    }
                },
                sinTipos(),
                Clock.systemUTC());
    }

    /** Sin reglas propias el tipo del vehículo no se consulta: este puerto no responde nada. */
    static TiposDeVehiculo sinTipos() {
        return new TiposDeVehiculo() {
            @Override
            public Mono<String> delVehiculo(UUID vehicleId) {
                return Mono.error(new AssertionError("no debe consultarse el tipo"));
            }

            @Override
            public Mono<Boolean> existe(String codigo) {
                return Mono.just(false);
            }
        };
    }

    static ReglaDeAlerta speeding(@Nullable Integer lecturas, @Nullable Integer limiteKmh) {
        return new ReglaDeAlerta(
                AlertType.SPEEDING,
                true,
                AlertSeverity.MEDIUM,
                lecturas,
                null,
                limiteKmh,
                null,
                null,
                null,
                null,
                null,
                List.of());
    }

    static ReglaDeAlerta longStop(@Nullable Integer segundos) {
        return new ReglaDeAlerta(
                AlertType.LONG_STOP,
                true,
                AlertSeverity.MEDIUM,
                null,
                segundos,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of());
    }

    /** Una regla de ese tipo con severidad dada y la activación indicada. */
    static ReglaDeAlerta de(AlertType tipo, AlertSeverity severidad, boolean activa) {
        var base = ReglaDeAlerta.porDefecto(tipo);
        return new ReglaDeAlerta(
                tipo,
                activa,
                severidad,
                base.lecturasDeExceso(),
                base.paradaMinimaS(),
                base.limiteGlobalKmh(),
                base.sinSenalS(),
                null,
                null,
                null,
                null,
                List.of());
    }

    static ReglaDeAlerta sinSenal(int segundos) {
        var base = ReglaDeAlerta.porDefecto(AlertType.NO_SIGNAL);
        return new ReglaDeAlerta(
                AlertType.NO_SIGNAL,
                true,
                base.severity(),
                null,
                null,
                null,
                segundos,
                null,
                null,
                null,
                null,
                List.of());
    }
}
