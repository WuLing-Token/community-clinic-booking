package com.clinic.appointment.config;

import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalTimeSerializer;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.format.DateTimeFormatter;

/**
 * 接口时间格式：日期时间 {@code yyyy-MM-ddTHH:mm:ss}，时间 {@code HH:mm:ss}。
 */
@Configuration
public class JacksonConfig {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer clinicJavaTime() {
        return builder -> {
            builder.serializerByType(java.time.LocalDateTime.class, new LocalDateTimeSerializer(DATE_TIME));
            builder.deserializerByType(java.time.LocalDateTime.class, new LocalDateTimeDeserializer(DATE_TIME));
            builder.serializerByType(java.time.LocalTime.class, new LocalTimeSerializer(TIME));
            builder.deserializerByType(java.time.LocalTime.class, new LocalTimeDeserializer(TIME));
        };
    }
}
