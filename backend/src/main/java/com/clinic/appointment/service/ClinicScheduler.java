package com.clinic.appointment.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 定时任务只负责触发，业务在 {@link ClinicMaintenanceService}。
 */
@Component
public class ClinicScheduler {

    private final ClinicMaintenanceService maintenance;

    public ClinicScheduler(ClinicMaintenanceService maintenance) {
        this.maintenance = maintenance;
    }

    @Scheduled(fixedDelayString = "${clinic.reminder.scan-ms:30000}")
    public void releaseExpiredUnpaid() {
        maintenance.releaseExpiredUnpaid();
    }

    @Scheduled(fixedDelayString = "${clinic.reminder.scan-ms:30000}")
    public void markNoShows() {
        maintenance.markNoShows();
    }

    @Scheduled(fixedDelayString = "${clinic.reminder.scan-ms:30000}")
    public void generateReminders() {
        maintenance.generateReminders();
    }
}
