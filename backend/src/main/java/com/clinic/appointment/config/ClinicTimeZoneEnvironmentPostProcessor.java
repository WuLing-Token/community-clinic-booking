package com.clinic.appointment.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;

/**
 * 在数据源和 Hibernate 创建之前，按 {@code clinic.timezone} 设置 JVM 默认时区。
 * 测试不会走 main，也要经过这里。
 */
public class ClinicTimeZoneEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        ClinicTimeZone.apply(environment.getProperty("clinic.timezone", ClinicTimeZone.DEFAULT_ID));
    }
}
