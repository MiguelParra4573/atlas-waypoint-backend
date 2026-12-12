package com.promethea.atlas.waypoint.common;

import io.r2dbc.spi.ConnectionFactory;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.data.convert.WritingConverter;
import org.springframework.data.r2dbc.convert.R2dbcCustomConversions;
import org.springframework.data.r2dbc.dialect.DialectResolver;

/**
 * Los enumerados del dominio se guardan como {@code varchar} con un CHECK en la base.
 *
 * <p>El dialecto de Postgres considera los enumerados tipos simples, así que sin un converter de
 * escritura el valor llega crudo al driver y falla con {@code Cannot encode parameter of type}. Un
 * único converter {@code Enum -> String} cubre todos los enumerados del proyecto; la lectura texto
 * -> enum ya la resuelve Spring con su {@code StringToEnumConverterFactory}.
 */
@Configuration(proxyBeanMethods = false)
public class R2dbcEnumConfig {

    @Bean
    public R2dbcCustomConversions r2dbcCustomConversions(ConnectionFactory connectionFactory) {
        return R2dbcCustomConversions.of(
                DialectResolver.getDialect(connectionFactory),
                List.of(EnumToStringWriter.INSTANCE));
    }

    @WritingConverter
    enum EnumToStringWriter implements Converter<Enum<?>, String> {
        INSTANCE;

        @Override
        public String convert(Enum<?> source) {
            return source.name();
        }
    }
}
