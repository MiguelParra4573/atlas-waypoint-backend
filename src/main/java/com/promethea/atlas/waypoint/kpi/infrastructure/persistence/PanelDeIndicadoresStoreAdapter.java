package com.promethea.atlas.waypoint.kpi.infrastructure.persistence;

import com.promethea.atlas.waypoint.kpi.application.PanelDeIndicadoresStore;
import com.promethea.atlas.waypoint.kpi.domain.AjusteDeIndicador;
import com.promethea.atlas.waypoint.kpi.domain.Indicador;
import com.promethea.atlas.waypoint.kpi.domain.PanelDeIndicadores;
import io.r2dbc.spi.Readable;
import java.util.Objects;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** La tabla {@code kpi_setting}, con una fila fija por {@link Indicador}. */
@Component
public class PanelDeIndicadoresStoreAdapter implements PanelDeIndicadoresStore {

    private final DatabaseClient db;

    public PanelDeIndicadoresStoreAdapter(DatabaseClient db) {
        this.db = db;
    }

    @Override
    public Mono<PanelDeIndicadores> leer() {
        return db.sql(
                        "SELECT code, visible, target::float8 AS target FROM kpi_setting"
                                + " ORDER BY position")
                .map(PanelDeIndicadoresStoreAdapter::aAjuste)
                .all()
                .collectList()
                .map(PanelDeIndicadores::new);
    }

    @Override
    @Transactional
    public Mono<Void> guardar(PanelDeIndicadores panel) {
        // Bloquea la tabla para otros guardados: dos a la vez no se mezclan.
        return db.sql("LOCK TABLE kpi_setting IN SHARE ROW EXCLUSIVE MODE")
                .then()
                .thenMany(
                        Flux.fromIterable(panel.ajustes())
                                .index()
                                .concatMap(par -> actualizar(par.getT1() + 1, par.getT2())))
                .then();
    }

    private Mono<Void> actualizar(long posicion, AjusteDeIndicador ajuste) {
        var sentencia =
                db.sql(
                                "UPDATE kpi_setting SET visible = :visible, position = :posicion,"
                                        + " target = :meta WHERE code = :codigo")
                        .bind("visible", ajuste.visible())
                        .bind("posicion", (int) posicion)
                        .bind("codigo", ajuste.indicador().name());
        Double meta = ajuste.meta();
        return (meta == null
                        ? sentencia.bindNull("meta", Double.class)
                        : sentencia.bind("meta", meta))
                .then();
    }

    private static AjusteDeIndicador aAjuste(Readable fila) {
        return new AjusteDeIndicador(
                Indicador.valueOf(Objects.requireNonNull(fila.get("code", String.class))),
                Boolean.TRUE.equals(fila.get("visible", Boolean.class)),
                fila.get("target", Double.class));
    }
}
