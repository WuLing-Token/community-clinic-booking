package com.clinic.appointment.slot;

import com.clinic.appointment.domain.ClinicSlot;
import com.clinic.appointment.support.ClinicFixtures.DoctorAccount;
import com.clinic.appointment.support.ClinicFixtures.SlotBundle;
import com.clinic.appointment.support.ClinicTestSupport;
import com.clinic.appointment.support.SqlCaptureInspector;
import jakarta.persistence.OptimisticLockException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 号源实体上的行锁查询和 version 字段已经在骨架里，这里确认它们真的生效。
 * 对外的并发预约仍等预约接口，见 {@code SlotConcurrencyTest}。
 */
@DisplayName("号源锁映射")
@TestPropertySource(properties = "spring.jpa.properties.hibernate.session_factory.statement_inspector="
        + "com.clinic.appointment.support.SqlCaptureInspector")
class SlotLockMappingTest extends ClinicTestSupport {

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    @DisplayName("号源行锁查询会带上 FOR UPDATE")
    void 号源行锁查询会带上FOR_UPDATE() {
        DoctorAccount doctor = fixtures.newDoctor(com.clinic.appointment.support.ClinicFixtures.uid("lk"));
        SlotBundle bundle = fixtures.openSlot(doctor, LocalDate.of(2027, 3, 2), "AM",
                LocalTime.of(8, 0), LocalTime.of(8, 30), 3);
        SqlCaptureInspector.clear();
        // lockById 自己不开启事务，必须包在调用方的事务里才会发出 FOR UPDATE。
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            ClinicSlot locked = fixtures.lockSlot(bundle.slot().getId());
            assertEquals(bundle.slot().getId(), locked.getId());
        });
        String sql = String.join("\n", SqlCaptureInspector.statements()).toLowerCase();
        assertTrue(sql.contains("clinic_slot"), sql);
        assertTrue(sql.contains("for update"), "应出现 SELECT ... FOR UPDATE，实际 SQL：\n" + sql);
    }

    @Test
    @DisplayName("号源版本冲突时后写失败，已提交的占用数保持不变且不为负")
    void 号源版本冲突时后写失败() {
        DoctorAccount doctor = fixtures.newDoctor(com.clinic.appointment.support.ClinicFixtures.uid("ver"));
        SlotBundle bundle = fixtures.openSlot(doctor, LocalDate.of(2027, 3, 3), "AM",
                LocalTime.of(8, 0), LocalTime.of(8, 30), 4);
        ClinicSlot stale = fixtures.reloadSlot(bundle.slot().getId());
        int oldVersion = stale.getVersion();
        assertEquals(0, oldVersion);
        fixtures.fillSeats(bundle.slot().getId(), 1);

        stale.setBookedCount(3);
        RuntimeException thrown = assertThrows(RuntimeException.class, () -> fixtures.saveSlot(stale));
        assertTrue(乐观锁异常(thrown), thrown.toString());

        ClinicSlot fresh = fixtures.reloadSlot(bundle.slot().getId());
        assertEquals(1, fresh.getBookedCount());
        assertTrue(fresh.getBookedCount() >= 0);
        assertTrue(fresh.getBookedCount() <= fresh.getCapacity());
        assertTrue(fresh.getVersion() > oldVersion);
    }

    private static boolean 乐观锁异常(Throwable ex) {
        while (ex != null) {
            if (ex instanceof ObjectOptimisticLockingFailureException || ex instanceof OptimisticLockException) {
                return true;
            }
            ex = ex.getCause();
        }
        return false;
    }
}
