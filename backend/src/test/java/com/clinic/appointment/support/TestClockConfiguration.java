package com.clinic.appointment.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 为测试容器提供唯一的 {@code Clock}。起点固定在上海时区，避免依赖机器当前时间。
 */
@TestConfiguration
public class TestClockConfiguration {

    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    public static final LocalDateTime START = LocalDateTime.of(2026, 12, 16, 8, 0);

    /**
     * Bean 名不用 clock，避免和业务侧同名的系统时钟冲突。
     * {@code @Primary} 让注入 {@link java.time.Clock} 的服务拿到这只可拨动的钟。
     */
    @Bean
    @Primary
    public MutableClock mutableClock() {
        return new MutableClock(START, ZONE);
    }
}
