package com.clinic.appointment.service;

import com.clinic.appointment.common.BusinessException;
import com.clinic.appointment.common.SlotCutter;
import com.clinic.appointment.common.VisitSets;
import com.clinic.appointment.domain.ClinicSchedule;
import com.clinic.appointment.domain.ClinicSlot;
import com.clinic.appointment.domain.Doctor;
import com.clinic.appointment.domain.ScheduleTemplate;
import com.clinic.appointment.dto.Requests.GenerateRequest;
import com.clinic.appointment.dto.Requests.TemplateRequest;
import com.clinic.appointment.dto.Views.GenerateResult;
import com.clinic.appointment.dto.Views.ScheduleView;
import com.clinic.appointment.dto.Views.TemplateView;
import com.clinic.appointment.repo.AppointmentRepository;
import com.clinic.appointment.repo.ClinicScheduleRepository;
import com.clinic.appointment.repo.ClinicSlotRepository;
import com.clinic.appointment.repo.DepartmentRepository;
import com.clinic.appointment.repo.DoctorRepository;
import com.clinic.appointment.repo.ScheduleTemplateRepository;
import com.clinic.appointment.repo.UserAccountRepository;
import com.clinic.appointment.security.SecurityUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class ScheduleAdminService {

    private final ScheduleTemplateRepository templates;
    private final ClinicScheduleRepository schedules;
    private final ClinicSlotRepository slots;
    private final DoctorRepository doctors;
    private final DepartmentRepository departments;
    private final UserAccountRepository users;
    private final AppointmentRepository appointments;
    private final ScheduleWriter writer;
    private final ViewAssembler assembler;

    public ScheduleAdminService(ScheduleTemplateRepository templates, ClinicScheduleRepository schedules,
                                ClinicSlotRepository slots, DoctorRepository doctors, DepartmentRepository departments,
                                UserAccountRepository users, AppointmentRepository appointments, ScheduleWriter writer,
                                ViewAssembler assembler) {
        this.templates = templates;
        this.schedules = schedules;
        this.slots = slots;
        this.doctors = doctors;
        this.departments = departments;
        this.users = users;
        this.appointments = appointments;
        this.writer = writer;
        this.assembler = assembler;
    }

    public List<TemplateView> templates(Long doctorId) {
        List<ScheduleTemplate> rows = doctorId == null
                ? templates.findAllByOrderByDoctorIdAscWeekdayAscPeriodAsc()
                : templates.findByDoctorIdOrderByWeekdayAscPeriodAsc(doctorId);
        return rows.stream().map(this::templateView).toList();
    }

    @Transactional
    public TemplateView createTemplate(TemplateRequest request) {
        validate(request, null);
        Doctor doctor = doctors.findById(request.doctorId()).orElseThrow(() -> new BusinessException("医生不存在"));
        ScheduleTemplate template = new ScheduleTemplate();
        template.setDoctorId(doctor.getId());
        template.setDepartmentId(doctor.getDepartmentId());
        fill(template, request);
        return templateView(templates.save(template));
    }

    @Transactional
    public TemplateView updateTemplate(Long id, TemplateRequest request) {
        ScheduleTemplate template = templates.findById(id).orElseThrow(() -> new BusinessException("周模板不存在"));
        validate(request, id);
        Doctor doctor = doctors.findById(request.doctorId()).orElseThrow(() -> new BusinessException("医生不存在"));
        template.setDoctorId(doctor.getId());
        template.setDepartmentId(doctor.getDepartmentId());
        fill(template, request);
        return templateView(template);
    }

    @Transactional
    public void deleteTemplate(Long id) {
        if (!templates.existsById(id)) {
            throw new BusinessException("周模板不存在");
        }
        templates.deleteById(id);
    }

    public GenerateResult generate(GenerateRequest request) {
        long span = ChronoUnit.DAYS.between(request.startDate(), request.endDate());
        if (span < 0) {
            throw new BusinessException("开始日期不能晚于结束日期");
        }
        if (span > 30) {
            throw new BusinessException("日期跨度最多 31 天");
        }
        List<Doctor> targets = new ArrayList<>();
        if (request.doctorIds() == null || request.doctorIds().isEmpty()) {
            targets.addAll(doctors.findByEnabledTrueOrderByIdAsc());
        } else {
            for (Long doctorId : request.doctorIds()) {
                targets.add(doctors.findById(doctorId).orElseThrow(() -> new BusinessException("医生不存在")));
            }
        }
        boolean publish = Boolean.TRUE.equals(request.publish());
        int createdSchedules = 0;
        int createdSlots = 0;
        int skipped = 0;
        for (Doctor doctor : targets) {
            List<ScheduleTemplate> enabled = templates.findByDoctorIdAndEnabledTrue(doctor.getId());
            for (LocalDate date = request.startDate(); !date.isAfter(request.endDate()); date = date.plusDays(1)) {
                int weekday = date.getDayOfWeek().getValue();
                for (ScheduleTemplate template : enabled) {
                    if (!template.getWeekday().equals(weekday)) {
                        continue;
                    }
                    try {
                        ScheduleWriter.Result result = writer.write(template, date, publish);
                        createdSchedules += result.schedules();
                        createdSlots += result.slots();
                        skipped += result.skipped();
                    } catch (DataIntegrityViolationException ex) {
                        skipped++;
                    }
                }
            }
        }
        return new GenerateResult(createdSchedules, createdSlots, skipped);
    }

    public List<ScheduleView> mine(LocalDate from, LocalDate to) {
        Doctor doctor = doctors.findByUserId(SecurityUtils.current().userId())
                .orElseThrow(() -> new BusinessException("医生档案不存在"));
        return list(from, to, null, doctor.getId(), null);
    }

    public List<ScheduleView> list(LocalDate from, LocalDate to, Long departmentId, Long doctorId, String status) {
        List<ClinicSchedule> rows;
        if (doctorId != null) {
            rows = new ArrayList<>(schedules.findByDoctorIdAndWorkDateBetweenOrderByWorkDateAscPeriodAsc(doctorId, from, to));
        } else {
            rows = new ArrayList<>(schedules.findByWorkDateBetweenOrderByWorkDateAscIdAsc(from, to));
        }
        if (departmentId != null) {
            rows.removeIf(row -> !departmentId.equals(row.getDepartmentId()));
        }
        if (status != null) {
            rows.removeIf(row -> !status.equals(row.getStatus()));
        }
        rows.sort(Comparator.comparing(ClinicSchedule::getWorkDate)
                .thenComparing(ClinicSchedule::getPeriod)
                .thenComparing(ClinicSchedule::getId));
        return assembler.schedules(rows);
    }

    @Transactional
    public ScheduleView publish(Long id) {
        ClinicSchedule schedule = require(id);
        schedule.setStatus("PUBLISHED");
        return assembler.schedules(List.of(schedule)).get(0);
    }

    @Transactional
    public ScheduleView unpublish(Long id) {
        ClinicSchedule schedule = require(id);
        long active = appointments.countByScheduleIdAndStatusIn(id, VisitSets.ACTIVE);
        if (active > 0) {
            throw new BusinessException("仍有未完成挂号，不能停挂");
        }
        schedule.setStatus("UNPUBLISHED");
        return assembler.schedules(List.of(schedule)).get(0);
    }

    @Transactional
    public void deleteSchedule(Long id) {
        ClinicSchedule schedule = require(id);
        if (!appointments.findByScheduleId(id).isEmpty()) {
            throw new BusinessException("该排班已有挂号，不能删除");
        }
        List<ClinicSlot> slotRows = slots.findByScheduleIdOrderBySlotIndexAsc(id);
        if (slotRows.stream().anyMatch(slot -> slot.getBookedCount() != null && slot.getBookedCount() > 0)) {
            throw new BusinessException("号源仍被占用，不能删除");
        }
        slots.deleteAll(slotRows);
        schedules.delete(schedule);
    }

    private ClinicSchedule require(Long id) {
        return schedules.findById(id).orElseThrow(() -> new BusinessException("排班不存在"));
    }

    private void validate(TemplateRequest request, Long ignoreId) {
        if (request.weekday() < 1 || request.weekday() > 7) {
            throw new BusinessException("星期必须是 1 到 7");
        }
        if (!"AM".equals(request.period()) && !"PM".equals(request.period())) {
            throw new BusinessException("时段只能是上午或下午");
        }
        if (request.slotMinutes() < 1 || request.slotMinutes() > 240) {
            throw new BusinessException("时段粒度需在 1 到 240 分钟之间");
        }
        if (request.capacity() < 1 || request.capacity() > 99) {
            throw new BusinessException("每时段号源数量需在 1 到 99 之间");
        }
        SlotCutter.cut(request.startTime(), request.endTime(), request.slotMinutes());
        templates.findByDoctorIdAndWeekdayAndPeriod(request.doctorId(), request.weekday(), request.period())
                .filter(existing -> ignoreId == null || !ignoreId.equals(existing.getId()))
                .ifPresent(existing -> {
                    throw new BusinessException("该医生在该星期的此时段已有模板");
                });
    }

    private void fill(ScheduleTemplate template, TemplateRequest request) {
        template.setWeekday(request.weekday());
        template.setPeriod(request.period());
        template.setStartTime(request.startTime());
        template.setEndTime(request.endTime());
        template.setSlotMinutes(request.slotMinutes());
        template.setCapacity(request.capacity());
        template.setEnabled(Boolean.TRUE.equals(request.enabled()));
    }

    private TemplateView templateView(ScheduleTemplate template) {
        String doctorName = doctors.findById(template.getDoctorId())
                .flatMap(doctor -> users.findById(doctor.getUserId()))
                .map(user -> user.getRealName())
                .orElse("");
        String departmentName = departments.findById(template.getDepartmentId()).map(row -> row.getName()).orElse("");
        return assembler.template(template, doctorName, departmentName);
    }
}
