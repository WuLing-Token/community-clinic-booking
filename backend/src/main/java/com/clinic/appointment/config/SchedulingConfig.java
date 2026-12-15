package com.clinic.appointment.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 定时任务开关。测试里关掉，改为直接调用维护方法。
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "clinic.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
