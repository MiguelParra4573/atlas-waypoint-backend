package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.delivery.application.FiltroDeEntregas;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.convert.R2dbcConverter;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * El listado filtrado de entregas sueltas; los paquetes se ven en su jornada. El {@code WHERE} se
 * arma solo con los filtros que vienen: las condiciones son texto fijo de esta clase y los valores
 * van siempre enlazados.
 */
@Component
class ListadoDeEntregas {

    private final DatabaseClient client;
    private final R2dbcConverter conversor;

    ListadoDeEntregas(DatabaseClient client, R2dbcConverter conversor) {
        this.client = client;
        this.conversor = conversor;
    }

    Flux<Delivery> pagina(FiltroDeEntregas filtro, PageParams pagina) {
        Where where = Where.de(filtro);
        String orden = filtro.ascendente() ? "ASC" : "DESC";
        // El id desempata: sin él, dos entregas a la misma hora podrían repetirse entre páginas.
        String sql =
                "SELECT d.* FROM delivery d"
                        + where.sql()
                        + " ORDER BY d.planned_start "
                        + orden
                        + ", d.id LIMIT :limite OFFSET :desplazamiento";
        return where.enlazar(client.sql(sql))
                .bind("limite", pagina.size())
                .bind("desplazamiento", pagina.desplazamiento())
                .map((fila, meta) -> conversor.read(Delivery.class, fila, meta))
                .all();
    }

    Mono<Long> contar(FiltroDeEntregas filtro) {
        Where where = Where.de(filtro);
        return where.enlazar(client.sql("SELECT count(*) AS n FROM delivery d" + where.sql()))
                .map((fila, meta) -> Objects.requireNonNull(fila.get("n", Long.class)))
                .one();
    }

    private static final class Where {

        private final List<String> condiciones = new ArrayList<>();
        private final Map<String, Object> valores = new LinkedHashMap<>();

        static Where de(FiltroDeEntregas f) {
            Where where = new Where();
            where.condiciones.add("d.package_code IS NULL");
            where.si("d.status = :estado", "estado", f.estado() == null ? null : f.estado().name());
            where.si("d.vehicle_id = :vehiculo", "vehiculo", f.vehicleId());
            where.si("d.origin_location_id = :origen", "origen", f.originLocationId());
            where.si(
                    "d.origin_location_id IN (SELECT l.id FROM location l JOIN distribution_center"
                        + " c ON l.name = c.name AND l.lat = c.lat AND l.lon = c.lon WHERE c.id ="
                        + " :centro)",
                    "centro",
                    f.originCenterId());
            where.si("d.destination_location_id = :destino", "destino", f.destinationLocationId());
            Boolean sinAsignar = f.sinAsignar();
            if (sinAsignar != null) {
                where.condiciones.add(
                        sinAsignar ? "d.vehicle_id IS NULL" : "d.vehicle_id IS NOT NULL");
            }
            where.si("d.planned_end > :desde", "desde", f.desde());
            where.si("d.planned_start < :hasta", "hasta", f.hasta());
            where.texto(f.texto());
            return where;
        }

        private void si(String condicion, String nombre, @Nullable Object valor) {
            if (valor != null) {
                condiciones.add(condicion);
                valores.put(nombre, valor);
            }
        }

        /**
         * {@code strpos} y no {@code LIKE}: así {@code %} y {@code _} son letras como las demás.
         * Las subconsultas no dependen de la fila: los nombres se normalizan una vez y no por cada
         * entrega.
         */
        private void texto(@Nullable String texto) {
            if (texto == null) {
                return;
            }
            String puntos =
                    "(SELECT l.id FROM location l WHERE strpos(lower(unaccent(l.name)),"
                            + " lower(unaccent(:texto))) > 0)";
            String nombre =
                    "d.origin_location_id IN "
                            + puntos
                            + " OR d.destination_location_id IN "
                            + puntos;
            valores.put("texto", texto);
            String placa = texto.replace("-", "").replace(" ", "");
            // Sin letras ni números no hay placa que buscar, y un trozo vacío las traería todas.
            if (placa.isEmpty()) {
                condiciones.add("(" + nombre + ")");
                return;
            }
            condiciones.add(
                    "("
                            + nombre
                            + " OR d.vehicle_id IN (SELECT v.id FROM vehicle v WHERE"
                            + " strpos(lower(replace(v.plate, '-', '')), lower(:placa)) > 0))");
            valores.put("placa", placa);
        }

        String sql() {
            return " WHERE " + String.join(" AND ", condiciones);
        }

        DatabaseClient.GenericExecuteSpec enlazar(DatabaseClient.GenericExecuteSpec sql) {
            DatabaseClient.GenericExecuteSpec actual = sql;
            for (Map.Entry<String, Object> valor : valores.entrySet()) {
                actual = actual.bind(valor.getKey(), valor.getValue());
            }
            return actual;
        }
    }
}
