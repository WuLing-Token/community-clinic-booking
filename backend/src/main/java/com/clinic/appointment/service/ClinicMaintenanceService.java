package com.clinic.appointment.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 定时任务的业务入口。测试直接调用这三个方法，不必等待调度周期。
 */
@Service
public class ClinicMaintenanceService {

    private static final Logger log = LoggerFactory.getLogger(ClinicMaintenanceService.class);

    private final BookingService bookingService;
    private final VisitFlowService visitFlowService;
    private final ReminderService reminderService;

    public ClinicMaintenanceService(BookingService bookingService, VisitFlowService visitFlowService,
                                    ReminderService reminderService) {
        this.bookingService = bookingService;
        this.visitFlowService = visitFlowService;
        this.reminderService = reminderService;
    }

    public int releaseExpiredUnpaid() {
        int count = bookingService.releaseExpiredUnpaid();
        if (count > 0) {
            log.info("超时释放未支付挂号 {} 笔", count);
        }
        return count;
    }

    public int markNoShows() {
        int count = visitFlowService.markNoShows();
        if (count > 0) {
            log.info("自动标记爽约 {} 笔", count);
        }
        return count;
    }

    public int generateReminders() {
        int count = reminderService.generateReminders();
        if (count > 0) {
            log.info("处理就诊提醒 {} 条", count);
        }
        return count;
    }
}
