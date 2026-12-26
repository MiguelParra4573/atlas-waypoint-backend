package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import java.util.Optional;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

/**
 * Distingue el campo ausente ({@code null}) del {@code null} explícito ({@code Optional} vacío). El
 * deserializador de {@code Optional} de Jackson devuelve vacío en los dos casos, y con eso una
 * edición que no envía la exención la borraría.
 */
public class ExemptionFieldDeserializer extends ValueDeserializer<Optional<ExemptionDto>> {

    @Override
    public Optional<ExemptionDto> deserialize(JsonParser parser, DeserializationContext contexto) {
        return Optional.of(contexto.readValue(parser, ExemptionDto.class));
    }

    @Override
    public Optional<ExemptionDto> getNullValue(DeserializationContext contexto) {
        return Optional.empty();
    }

    @Override
    public @Nullable Object getAbsentValue(DeserializationContext contexto) {
        return null;
    }
}
