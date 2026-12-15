package com.clinic.appointment;

import com.clinic.appointment.config.ClinicProperties;
import com.clinic.appointment.config.ClinicTimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(ClinicProperties.class)
public class ClinicApplication {

    public static void main(String[] args) {
        // 必须在 Spring 启动前设置。JDBC 驱动会按 JVM 默认时区解释 TIME，
        // 若这里仍是 UTC，而 hibernate.jdbc.time_zone 是上海，种子时段会提前 8 小时。
        ClinicTimeZone.apply(ClinicTimeZone.resolveEarly());
        SpringApplication.run(ClinicApplication.class, args);
    }
}
