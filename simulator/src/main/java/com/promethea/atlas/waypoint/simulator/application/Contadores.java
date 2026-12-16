package com.promethea.atlas.waypoint.simulator.application;

import com.promethea.atlas.waypoint.simulator.domain.Paso;
import com.promethea.atlas.waypoint.simulator.domain.TipoDeRuido;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.LongAdder;

/**
 * Los números de la corrida (etapa 6). Los suman muchos hilos a la vez: {@link LongAdder} no pierde
 * ninguna cuenta, y el mapa de episodios se llena en el constructor y después solo se lee.
 */
public class Contadores {

    private final LongAdder publicados = new LongAdder();
    private final LongAdder duplicados = new LongAdder();
    private final LongAdder desordenados = new LongAdder();
    private final Map<TipoDeRuido, LongAdder> episodios = new EnumMap<>(TipoDeRuido.class);

    public Contadores() {
        for (TipoDeRuido tipo : TipoDeRuido.values()) {
            episodios.put(tipo, new LongAdder());
        }
    }

    public void registrar(Paso paso) {
        publicados.add(paso.aPublicar().size());
        if (paso.ruido().tipo() == TipoDeRuido.DUPLICADO) {
            duplicados.increment();
        }
        if (paso.desordenada()) {
            desordenados.increment();
        }
        if (paso.ruido().empieza()) {
            Objects.requireNonNull(episodios.get(paso.ruido().tipo())).increment();
        }
    }

    public Reporte reporte() {
        Map<TipoDeRuido, Long> porTipo = new EnumMap<>(TipoDeRuido.class);
        episodios.forEach((tipo, contador) -> porTipo.put(tipo, contador.sum()));
        return new Reporte(
                publicados.sum(), duplicados.sum(), desordenados.sum(), Map.copyOf(porTipo));
    }
}
