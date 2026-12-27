package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Candidata;
import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import java.time.Duration;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Regla {@code DELIVERY_DELAYED}: la ventana planificada venció y la entrega no está entregada. Es
 * la regla degradada, sin ETA. Compara con la hora de la lectura y no con la del reloj, para
 * probarla sin fijar la hora del sistema.
 *
 * <p>Decisión G-WPT-007 (degradada y explícita): la alerta se crea cuando la hora actual es
 * posterior al fin de la ventana planificada y la entrega no está {@code DELIVERED}. No hay ETA ni
 * cálculo de ruta.
 *
 * <p>Decisión G-WPT-037: no cesa por posición. La cierra P13 al pasar la entrega a {@code
 * DELIVERED}, llamando a {@link AlertService#resolverPorEntrega}.
 */
@Component
public class DeliveryDelayedRule implements AlertRule {

    private final EntregasVigiladas entregas;

    public DeliveryDelayedRule(EntregasVigiladas entregas) {
        this.entregas = entregas;
    }

    @Override
    public AlertType tipo() {
        return AlertType.DELIVERY_DELAYED;
    }

    @Override
    public Mono<Boolean> cesa(PosicionEvaluada posicion) {
        return Mono.just(false);
    }

    @Override
    public Mono<Candidata> evaluar(PosicionEvaluada posicion) {
        return entregas.activaDe(posicion.vehicleId())
                .filter(
                        entrega ->
                                !entrega.entregada() && posicion.ts().isAfter(entrega.plannedEnd()))
                .map(
                        entrega ->
                                Candidata.deEntrega(posicion.vehicleId(), entrega.deliveryId())
                                        .conMotivo(motivo(posicion, entrega)));
    }

    /** Minutos de retraso; no hay un límite con el que compararlos. */
    private static MotivoDeAlerta motivo(PosicionEvaluada posicion, EntregaVigilada entrega) {
        Duration retraso = Duration.between(entrega.plannedEnd(), posicion.ts());
        return MotivoDeAlerta.en(posicion.punto()).conMedida(MotivoDeAlerta.minutos(retraso), null);
    }
}
