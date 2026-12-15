package com.clinic.appointment.booking;

import com.clinic.appointment.domain.ClinicSlot;
import com.clinic.appointment.domain.VisitStatus;
import com.clinic.appointment.support.ApiResult;
import com.clinic.appointment.support.ClinicFixtures;
import com.clinic.appointment.support.ClinicFixtures.DoctorAccount;
import com.clinic.appointment.support.ClinicFixtures.PatientAccount;
import com.clinic.appointment.support.ClinicFixtures.SlotBundle;
import com.clinic.appointment.support.SqlCaptureInspector;
import com.clinic.appointment.support.TestClockConfiguration;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 同一号源的并发扣减。预约接口还没落地，先把用例写好并禁用。
 * 时间点放在 2027-01-04，晚于测试时钟和当前机器时间，避免「时段已过」把并发结果搅乱。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "clinic.scheduling.enabled=false")
@ActiveProfiles({"h2", "test"})
@Import(TestClockConfiguration.class)
@TestPropertySource(properties = "spring.jpa.properties.hibernate.session_factory.statement_inspector="
        + "com.clinic.appointment.support.SqlCaptureInspector")
@DisplayName("号源并发扣减")
class SlotConcurrencyTest {

    private static final int 并发数 = 80;
    private static final LocalDate 出诊日 = LocalDate.of(2027, 1, 4);

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ApplicationContext applicationContext;

    private ClinicFixtures fixtures;

    @BeforeEach
    void 准备夹具() {
        fixtures = ClinicFixtures.from(applicationContext);
        fixtures.clock().set(TestClockConfiguration.START);
    }

    @Test
    @Timeout(value = 3, unit = TimeUnit.MINUTES)
    @Disabled("等待后端实现：预约接口用 SELECT ... FOR UPDATE 锁 clinic_slot，成功数等于容量且剩余为 0")
    @DisplayName("行锁路径：并发预约成功数恰好等于容量，剩余号源为 0 且不为负")
    void 行锁路径并发预约不超挂() throws Exception {
        结果 结果 = 并发预约(5);
        String sql = String.join("\n", SqlCaptureInspector.statements()).toLowerCase();
        assertTrue(sql.contains("for update"), "扣减时应出现 SELECT ... FOR UPDATE，实际 SQL：\n" + sql);
        assertEquals(5, 结果.成功数());
        断言没有超挂(结果, 5);
        assertTrue(结果.失败文案().stream().allMatch(this::是容量或繁忙),
                "失败文案应是号源已满或号源繁忙，请重试，实际：" + 结果.失败文案());
    }

    @Test
    @Timeout(value = 3, unit = TimeUnit.MINUTES)
    @Disabled("等待后端实现：预约扣减同时使用 version 乐观锁，冲突返回「号源繁忙，请重试」且不超挂")
    @DisplayName("乐观锁路径：并发预约成功数等于容量，version 随扣减推进，剩余不为负")
    void 乐观锁路径并发预约不超挂() throws Exception {
        结果 结果 = 并发预约(5);
        String sql = String.join("\n", SqlCaptureInspector.statements()).toLowerCase();
        assertTrue(sql.contains("update") && sql.contains("version") && sql.contains("clinic_slot"),
                "更新号源的 SQL 应带 version 条件，实际 SQL：\n" + sql);
        assertEquals(5, 结果.成功数());
        断言没有超挂(结果, 5);
        ClinicSlot slot = fixtures.reloadSlot(结果.号源编号());
        assertTrue(slot.getVersion() >= slot.getBookedCount(), "version=" + slot.getVersion());
        assertTrue(结果.失败文案().stream().allMatch(this::是容量或繁忙),
                "失败文案应是号源已满或号源繁忙，请重试，实际：" + 结果.失败文案());
    }

    @Test
    @Disabled("等待后端实现：同一就诊人不能重复占用同一号源")
    @DisplayName("同一就诊人同一时段不能重复挂号")
    void 同一就诊人同一时段不能重复挂号() throws Exception {
        DoctorAccount doctor = fixtures.newDoctor(ClinicFixtures.uid("dup"));
        SlotBundle bundle = fixtures.openSlot(doctor, 出诊日, "AM", LocalTime.of(8, 0), LocalTime.of(8, 30), 3);
        PatientAccount patient = fixtures.newPatient(ClinicFixtures.uid("dup"), "重复挂号", false);
        ApiResult first = 预约(patient, bundle.slot().getId());
        assertEquals(0, first.code(), first.message());
        assertEquals("UNPAID", first.data().get("status").asText());

        ApiResult second = 预约(patient, bundle.slot().getId());
        assertEquals(400, second.httpStatus());
        assertEquals(400, second.code());
        assertEquals("该就诊人已预约此时段", second.message());

        ClinicSlot slot = fixtures.reloadSlot(bundle.slot().getId());
        assertEquals(1, slot.getBookedCount());
        assertTrue(slot.getBookedCount() >= 0);
        long active = fixtures.appointmentsOfSchedule(bundle.schedule().getId()).stream()
                .filter(item -> bundle.slot().getId().equals(item.getSlotId()))
                .filter(item -> item.getStatus() != VisitStatus.CANCELLED)
                .count();
        assertEquals(1, active);
    }

    @Test
    @Disabled("等待后端实现：取消预约后把 bookedCount 还回去，后来的患者可以再挂")
    @DisplayName("取消预约后号源回补")
    void 取消预约后号源回补() throws Exception {
        DoctorAccount doctor = fixtures.newDoctor(ClinicFixtures.uid("bak"));
        SlotBundle bundle = fixtures.openSlot(doctor, 出诊日, "PM", LocalTime.of(14, 0), LocalTime.of(14, 30), 1);
        PatientAccount first = fixtures.newPatient(ClinicFixtures.uid("a"), "先挂", false);
        PatientAccount second = fixtures.newPatient(ClinicFixtures.uid("b"), "后挂", false);

        ApiResult booked = 预约(first, bundle.slot().getId());
        assertEquals(0, booked.code(), booked.message());
        long appointmentId = booked.data().get("id").asLong();
        assertEquals(1, fixtures.reloadSlot(bundle.slot().getId()).getBookedCount());

        ApiResult blocked = 预约(second, bundle.slot().getId());
        assertEquals(400, blocked.code(), blocked.message());
        assertEquals("号源已满", blocked.message());

        ApiResult cancelled = post("/api/patient/appointments/" + appointmentId + "/cancel",
                fixtures.token(first.user()), Map.of("reason", "临时有事"));
        assertEquals(0, cancelled.code(), cancelled.message());
        assertEquals("CANCELLED", cancelled.data().get("status").asText());
        assertEquals("CLOSED", cancelled.data().get("payStatus").asText());
        assertEquals(0, fixtures.reloadSlot(bundle.slot().getId()).getBookedCount());

        ApiResult again = 预约(second, bundle.slot().getId());
        assertEquals(0, again.code(), again.message());
        assertEquals(1, fixtures.reloadSlot(bundle.slot().getId()).getBookedCount());
        assertTrue(fixtures.reloadSlot(bundle.slot().getId()).getBookedCount() >= 0);
    }

    private 结果 并发预约(int capacity) throws Exception {
        DoctorAccount doctor = fixtures.newDoctor(ClinicFixtures.uid("race"));
        SlotBundle bundle = fixtures.openSlot(doctor, 出诊日, "AM", LocalTime.of(9, 0), LocalTime.of(9, 30), capacity);
        List<PatientAccount> patients = new ArrayList<>();
        for (int i = 0; i < 并发数; i++) {
            patients.add(fixtures.newPatient(ClinicFixtures.uid("c" + i), "并发" + i, false));
        }
        SqlCaptureInspector.clear();

        ExecutorService pool = Executors.newFixedThreadPool(并发数);
        java.util.concurrent.CountDownLatch ready = new java.util.concurrent.CountDownLatch(并发数);
        java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
        List<Future<ApiResult>> futures = new ArrayList<>();
        try {
            for (PatientAccount patient : patients) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    if (!start.await(30, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("并发起跑超时");
                    }
                    return 预约(patient, bundle.slot().getId());
                }));
            }
            assertTrue(ready.await(30, TimeUnit.SECONDS), "并发线程没有在超时内就位");
            start.countDown();
            List<ApiResult> results = new ArrayList<>();
            for (Future<ApiResult> future : futures) {
                results.add(future.get(60, TimeUnit.SECONDS));
            }
            int success = 0;
            List<Long> ids = new ArrayList<>();
            List<String> failures = new ArrayList<>();
            for (ApiResult result : results) {
                if (result.httpStatus() == 200 && result.code() == 0) {
                    success++;
                    assertEquals("UNPAID", result.data().get("status").asText());
                    assertEquals("UNPAID", result.data().get("payStatus").asText());
                    ids.add(result.data().get("id").asLong());
                } else if (result.httpStatus() == 400 && result.code() == 400) {
                    failures.add(result.message());
                } else {
                    throw new AssertionError("出现未预期响应：HTTP " + result.httpStatus() + " " + result.body());
                }
            }
            assertEquals(并发数, success + failures.size());
            assertEquals(success, ids.stream().distinct().count(), "成功响应不应重复返回同一张挂号单");
            return new 结果(bundle.slot().getId(), bundle.schedule().getId(), success, failures);
        } finally {
            start.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS), "并发线程没有在超时内结束");
        }
    }

    private void 断言没有超挂(结果 结果, int capacity) {
        ClinicSlot slot = fixtures.reloadSlot(结果.号源编号());
        assertEquals(capacity, slot.getCapacity());
        assertEquals(结果.成功数(), slot.getBookedCount(), "成功数应等于已占用号源");
        assertEquals(0, slot.getCapacity() - slot.getBookedCount(), "剩余号源应为 0");
        assertTrue(slot.getBookedCount() >= 0, "剩余号源不能为负，bookedCount=" + slot.getBookedCount());
        long active = fixtures.appointmentsOfSchedule(结果.排班编号()).stream()
                .filter(item -> item.getSlotId() != null && item.getSlotId() == 结果.号源编号())
                .filter(item -> item.getStatus() == VisitStatus.UNPAID || item.getStatus() == VisitStatus.BOOKED
                        || item.getStatus() == VisitStatus.CHECKED_IN || item.getStatus() == VisitStatus.IN_VISIT)
                .count();
        assertEquals(结果.成功数(), active);
    }

    private boolean 是容量或繁忙(String message) {
        return "号源已满".equals(message) || "号源繁忙，请重试".equals(message);
    }

    private ApiResult 预约(PatientAccount patient, long slotId) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("slotId", slotId);
        body.put("visitorId", patient.visitor().getId());
        body.put("symptomText", "头晕");
        body.put("tags", List.of());
        return post("/api/patient/appointments", fixtures.token(patient.user()), body);
    }

    private ApiResult post(String path, String token, Object body) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        if (token != null) {
            headers.setBearerAuth(token);
        }
        ResponseEntity<String> response = rest.exchange(path, HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
        return ApiResult.parse(response.getStatusCode().value(), response.getBody(), objectMapper);
    }

    private record 结果(long 号源编号, long 排班编号, int 成功数, List<String> 失败文案) {
    }
}
