package com.clinic.appointment.service;

import com.clinic.appointment.common.SlotCutter;
import com.clinic.appointment.domain.ClinicSchedule;
import com.clinic.appointment.domain.ClinicSlot;
import com.clinic.appointment.domain.ScheduleTemplate;
import com.clinic.appointment.repo.ClinicScheduleRepository;
import com.clinic.appointment.repo.ClinicSlotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 单条排班单独提交。已存在的「医生 + 日期 + 上下午」记为跳过，并发撞唯一约束时由外层捕获。
 */
@Service
public class ScheduleWriter {

    public record Result(int schedules, int slots, int skipped) {
    }

    private final ClinicScheduleRepository schedules;
    private final ClinicSlotRepository slots;

    public ScheduleWriter(ClinicScheduleRepository schedules, ClinicSlotRepository slots) {
        this.schedules = schedules;
        this.slots = slots;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Result write(ScheduleTemplate template, LocalDate date, boolean publish) {
        if (schedules.findByDoctorIdAndWorkDateAndPeriod(template.getDoctorId(), date, template.getPeriod()).isPresent()) {
            return new Result(0, 0, 1);
        }
        ClinicSchedule schedule = new ClinicSchedule();
        schedule.setDoctorId(template.getDoctorId());
        schedule.setDepartmentId(template.getDepartmentId());
        schedule.setTemplateId(template.getId());
        schedule.setWorkDate(date);
        schedule.setPeriod(template.getPeriod());
        schedule.setStartTime(template.getStartTime());
        schedule.setEndTime(template.getEndTime());
        schedule.setStatus(publish ? "PUBLISHED" : "UNPUBLISHED");
        schedules.saveAndFlush(schedule);
        List<LocalTime[]> pieces = SlotCutter.cut(template.getStartTime(), template.getEndTime(), template.getSlotMinutes());
        int index = 1;
        for (LocalTime[] piece : pieces) {
            ClinicSlot slot = new ClinicSlot();
            slot.setScheduleId(schedule.getId());
            slot.setSlotIndex(index++);
            slot.setStartTime(piece[0]);
            slot.setEndTime(piece[1]);
            slot.setCapacity(template.getCapacity());
            slot.setBookedCount(0);
            slots.save(slot);
        }
        return new Result(1, pieces.size(), 0);
    }
}
