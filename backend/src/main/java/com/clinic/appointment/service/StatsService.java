package com.clinic.appointment.service;

import com.clinic.appointment.common.DateRanges;
import com.clinic.appointment.common.Labels;
import com.clinic.appointment.common.VisitSets;
import com.clinic.appointment.domain.Appointment;
import com.clinic.appointment.domain.ClinicSchedule;
import com.clinic.appointment.domain.ClinicSlot;
import com.clinic.appointment.domain.Department;
import com.clinic.appointment.domain.Doctor;
import com.clinic.appointment.domain.UserAccount;
import com.clinic.appointment.domain.VisitStatus;
import com.clinic.appointment.dto.Views.DailyStat;
import com.clinic.appointment.dto.Views.DoctorStat;
import com.clinic.appointment.dto.Views.NamedStat;
import com.clinic.appointment.dto.Views.PieItem;
import com.clinic.appointment.dto.Views.StatsView;
import com.clinic.appointment.repo.AppointmentRepository;
import com.clinic.appointment.repo.ClinicScheduleRepository;
import com.clinic.appointment.repo.ClinicSlotRepository;
import com.clinic.appointment.repo.DepartmentRepository;
import com.clinic.appointment.repo.DoctorRepository;
import com.clinic.appointment.repo.UserAccountRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 号源使用率、就诊量和爽约率。比率保留一位小数。
 */
@Service
public class StatsService {

    private final ClinicScheduleRepository schedules;
    private final ClinicSlotRepository slots;
    private final AppointmentRepository appointments;
    private final DepartmentRepository departments;
    private final DoctorRepository doctors;
    private final UserAccountRepository users;
    private final Clock clock;

    public StatsService(ClinicScheduleRepository schedules, ClinicSlotRepository slots, AppointmentRepository appointments,
                        DepartmentRepository departments, DoctorRepository doctors, UserAccountRepository users, Clock clock) {
        this.schedules = schedules;
        this.slots = slots;
        this.appointments = appointments;
        this.departments = departments;
        this.doctors = doctors;
        this.users = users;
        this.clock = clock;
    }

    public StatsView stats(LocalDate from, LocalDate to, Long departmentId, Long doctorId) {
        DateRanges.Range range = DateRanges.ending(from, to, LocalDate.now(clock), 7);
        List<ClinicSchedule> scheduleRows = new ArrayList<>(schedules.findByWorkDateBetweenOrderByWorkDateAscIdAsc(range.from(), range.to()));
        scheduleRows.removeIf(row -> departmentId != null && !departmentId.equals(row.getDepartmentId()));
        scheduleRows.removeIf(row -> doctorId != null && !doctorId.equals(row.getDoctorId()));
        Map<Long, ClinicSchedule> scheduleMap = new HashMap<>();
        for (ClinicSchedule row : scheduleRows) {
            scheduleMap.put(row.getId(), row);
        }
        List<ClinicSlot> slotRows = scheduleMap.isEmpty()
                ? List.of()
                : slots.findByScheduleIdInOrderBySlotIndexAsc(new ArrayList<>(scheduleMap.keySet()));
        List<Appointment> appointmentRows = new ArrayList<>(appointments.findByWorkDateBetween(range.from(), range.to()));
        appointmentRows.removeIf(row -> departmentId != null && !departmentId.equals(row.getDepartmentId()));
        appointmentRows.removeIf(row -> doctorId != null && !doctorId.equals(row.getDoctorId()));

        Map<LocalDate, Agg> daily = new LinkedHashMap<>();
        for (LocalDate date = range.from(); !date.isAfter(range.to()); date = date.plusDays(1)) {
            daily.put(date, new Agg());
        }
        Map<Long, Agg> byDept = new HashMap<>();
        Map<Long, Agg> byDoctor = new HashMap<>();
        Map<VisitStatus, Long> pie = new EnumMap<>(VisitStatus.class);
        long capacity = 0;
        long used = 0;
        long visits = 0;
        long bookings = 0;
        long noShow = 0;

        for (ClinicSlot slot : slotRows) {
            ClinicSchedule schedule = scheduleMap.get(slot.getScheduleId());
            if (schedule == null) {
                continue;
            }
            int cap = slot.getCapacity() == null ? 0 : slot.getCapacity();
            int booked = slot.getBookedCount() == null ? 0 : slot.getBookedCount();
            capacity += cap;
            used += booked;
            addSlot(daily.get(schedule.getWorkDate()), cap, booked);
            addSlot(byDept.computeIfAbsent(schedule.getDepartmentId(), id -> new Agg()), cap, booked);
            addSlot(byDoctor.computeIfAbsent(schedule.getDoctorId(), id -> new Agg()), cap, booked);
        }
        for (Appointment appointment : appointmentRows) {
            pie.merge(appointment.getStatus(), 1L, Long::sum);
            Agg day = daily.get(appointment.getWorkDate());
            Agg dept = byDept.computeIfAbsent(appointment.getDepartmentId(), id -> new Agg());
            Agg doc = byDoctor.computeIfAbsent(appointment.getDoctorId(), id -> new Agg());
            if (VisitSets.COUNTED_BOOKING.contains(appointment.getStatus())) {
                bookings++;
                addBooking(day);
                addBooking(dept);
                addBooking(doc);
            }
            if (appointment.getStatus() == VisitStatus.COMPLETED) {
                visits++;
                addVisit(day);
                addVisit(dept);
                addVisit(doc);
            }
            if (appointment.getStatus() == VisitStatus.NO_SHOW) {
                noShow++;
                addNoShow(day);
                addNoShow(dept);
                addNoShow(doc);
            }
        }

        Map<Long, Department> deptMap = indexDepartments();
        Map<Long, Doctor> doctorMap = new HashMap<>();
        doctors.findAll().forEach(row -> doctorMap.put(row.getId(), row));
        Map<Long, UserAccount> userMap = new HashMap<>();
        users.findAll().forEach(row -> userMap.put(row.getId(), row));

        List<DailyStat> dailyViews = new ArrayList<>();
        daily.forEach((date, agg) -> dailyViews.add(new DailyStat(date, agg.bookings, agg.visits, agg.noShow,
                agg.capacity, agg.used, rate(agg.used, agg.capacity))));
        List<NamedStat> deptViews = new ArrayList<>();
        byDept.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            Agg agg = entry.getValue();
            if (!agg.touched()) {
                return;
            }
            Department department = deptMap.get(entry.getKey());
            deptViews.add(new NamedStat(entry.getKey(), department == null ? "" : department.getName(),
                    agg.bookings, agg.visits, agg.noShow, agg.capacity, agg.used, rate(agg.used, agg.capacity)));
        });
        List<DoctorStat> doctorViews = new ArrayList<>();
        byDoctor.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            Agg agg = entry.getValue();
            if (!agg.touched()) {
                return;
            }
            Doctor doctor = doctorMap.get(entry.getKey());
            UserAccount user = doctor == null ? null : userMap.get(doctor.getUserId());
            Department department = doctor == null ? null : deptMap.get(doctor.getDepartmentId());
            doctorViews.add(new DoctorStat(entry.getKey(), user == null ? "" : user.getRealName(),
                    department == null ? "" : department.getName(), agg.bookings, agg.visits, agg.noShow,
                    agg.capacity, agg.used, rate(agg.used, agg.capacity)));
        });
        List<PieItem> pieViews = new ArrayList<>();
        for (VisitStatus status : VisitStatus.values()) {
            long value = pie.getOrDefault(status, 0L);
            if (value > 0) {
                pieViews.add(new PieItem(Labels.visit(status), value));
            }
        }
        return new StatsView(range.from(), range.to(), capacity, used, rate(used, capacity), visits, bookings, noShow,
                rate(noShow, bookings), dailyViews, deptViews, doctorViews, pieViews);
    }

    private Map<Long, Department> indexDepartments() {
        Map<Long, Department> map = new HashMap<>();
        departments.findAll().forEach(row -> map.put(row.getId(), row));
        return map;
    }

    private static void addSlot(Agg agg, int capacity, int used) {
        if (agg == null) {
            return;
        }
        agg.capacity += capacity;
        agg.used += used;
    }

    private static void addBooking(Agg agg) {
        if (agg != null) {
            agg.bookings++;
        }
    }

    private static void addVisit(Agg agg) {
        if (agg != null) {
            agg.visits++;
        }
    }

    private static void addNoShow(Agg agg) {
        if (agg != null) {
            agg.noShow++;
        }
    }

    static double rate(long numerator, long denominator) {
        if (denominator <= 0) {
            return 0d;
        }
        return BigDecimal.valueOf(numerator)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 1, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private static final class Agg {
        private long capacity;
        private long used;
        private long bookings;
        private long visits;
        private long noShow;

        private boolean touched() {
            return capacity > 0 || used > 0 || bookings > 0 || visits > 0 || noShow > 0;
        }
    }
}
