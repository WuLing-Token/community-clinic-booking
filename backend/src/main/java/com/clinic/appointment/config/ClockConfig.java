package com.clinic.appointment.config;

import com.clinic.appointment.common.AppClock;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import jakarta.annotation.PostConstruct;
import java.time.Clock;

/**
 * 全站唯一时钟。默认系统时区，测试可以声明自己的 {@link Clock} Bean 覆盖它。
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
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
