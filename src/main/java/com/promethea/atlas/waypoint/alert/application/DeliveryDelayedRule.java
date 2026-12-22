package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Candidata;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Regla {@code DELIVERY_DELAYED}: la ventana planificada venció y la entrega no está entregada. Es
 * la regla degradada, sin ETA (G-WPT-007). Compara con la hora de la lectura y no con la del reloj,
 * para probarla sin fijar la hora del sistema.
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
    public Mono<Candidata> evaluar(PosicionEvaluada posicion) {
        // Sin decidir G-WPT-024: una entrega PENDING cuyo vehículo nunca publica no llega aquí.
        return entregas.activaDe(posicion.vehicleId())
                .filter(
                        entrega ->
                                !entrega.entregada() && posicion.ts().isAfter(entrega.plannedEnd()))
                .map(entrega -> Candidata.deEntrega(posicion.vehicleId(), entrega.deliveryId()));
    }
}
