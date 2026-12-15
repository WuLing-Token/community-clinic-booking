package com.clinic.appointment.config;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.TimeZone;

/**
 * 把 JVM 默认时区钉在业务时区上，避免宿主机是 UTC 时 JDBC 把种子时段提前 8 小时。
 */
public final class ClinicTimeZone {

    public static final String DEFAULT_ID = "Asia/Shanghai";

    private ClinicTimeZone() {
    }

    /**
     * Spring 环境还没就绪时的取值：系统属性、环境变量，否则上海。
     */
    public static String resolveEarly() {
        String property = System.getProperty("clinic.timezone");
        if (property != null && !property.isBlank()) {
            return property.trim();
        }
        String env = System.getenv("CLINIC_TIMEZONE");
        if (env != null && !env.isBlank()) {
            return env.trim();
        }
        return DEFAULT_ID;
    }

    public static ZoneId apply(String zoneId) {
        String raw = zoneId == null || zoneId.isBlank() ? DEFAULT_ID : zoneId.trim();
        final ZoneId zone;
        try {
            zone = ZoneId.of(raw);
        } catch (DateTimeException ex) {
            throw new IllegalStateException("无法识别的业务时区：" + raw, ex);
        }
        TimeZone.setDefault(TimeZone.getTimeZone(zone));
        System.setProperty("user.timezone", zone.getId());
        return zone;
    }
}
