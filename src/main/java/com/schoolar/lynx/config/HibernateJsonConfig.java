package com.schoolar.lynx.config;

import org.hibernate.cfg.MappingSettings;
import org.hibernate.type.descriptor.WrapperOptions;
import org.hibernate.type.descriptor.java.JavaType;
import org.hibernate.type.format.FormatMapper;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

/**
 * Faz o Hibernate serializar colunas JSON (@JdbcTypeCode(SqlTypes.JSON)) com o ObjectMapper
 * do Jackson 3 configurado pelo Spring. Sem isso, o Hibernate procuraria o Jackson 2, que só
 * chega ao classpath como dependência transitiva.
 */
@Configuration
public class HibernateJsonConfig {

    @Bean
    public HibernatePropertiesCustomizer jsonFormatMapperCustomizer(ObjectMapper objectMapper) {
        return properties -> properties.put(MappingSettings.JSON_FORMAT_MAPPER, new JacksonFormatMapper(objectMapper));
    }

    static final class JacksonFormatMapper implements FormatMapper {

        private final ObjectMapper objectMapper;

        JacksonFormatMapper(ObjectMapper objectMapper) {
            this.objectMapper = objectMapper;
        }

        @Override
        public <T> T fromString(CharSequence value, JavaType<T> javaType, WrapperOptions options) {
            if (javaType.getJavaTypeClass() == String.class) {
                return javaType.cast(value.toString());
            }
            return objectMapper.readValue(value.toString(), objectMapper.constructType(javaType.getJavaType()));
        }

        @Override
        public <T> String toString(T value, JavaType<T> javaType, WrapperOptions options) {
            if (javaType.getJavaTypeClass() == String.class) {
                return (String) value;
            }
            return objectMapper.writerFor(objectMapper.constructType(javaType.getJavaType())).writeValueAsString(value);
        }
    }
}
