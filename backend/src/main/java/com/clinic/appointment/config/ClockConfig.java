package com.clinic.appointment.config;

import com.clinic.appointment.common.AppClock;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import jakarta.annotation.PostConstruct;
import java.time.Clock;
import java.time.ZoneId;

/**
 * 全站唯一时钟，时区与 {@code clinic.timezone} 一致，不随宿主机 TZ 变化。
 * 测试可以声明自己的 {@link Clock} Bean 覆盖它。
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock(ClinicProperties properties) {
        return Clock.system(ZoneId.of(properties.timezone()));
    }

    @Bean
    public ClockBinder clockBinder(ObjectProvider<Clock> clocks) {
        return new ClockBinder(clocks.getObject());
    }

    public static final class ClockBinder {
        private final Clock clock;

        public ClockBinder(Clock clock) {
            this.clock = clock;
        }

        @PostConstruct
        public void bind() {
            AppClock.bind(clock);
        }
    }
}
