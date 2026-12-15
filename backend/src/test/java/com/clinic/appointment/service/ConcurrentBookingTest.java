package com.clinic.appointment.service;

import com.clinic.appointment.domain.UserAccount;
import com.clinic.appointment.domain.UserRole;
import com.clinic.appointment.domain.Visitor;
import com.clinic.appointment.dto.Requests.BookRequest;
import com.clinic.appointment.support.ClinicSpringTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConcurrentBookingTest extends ClinicSpringTest {

    @Autowired
    private BookingService bookingService;

    @Test
    void concurrentBookingDoesNotExceedCapacity() throws Exception {
        int capacity = 5;
        int threads = 12;
        OpenedClinic clinic = openClinic(LocalDate.of(2026, 12, 17), capacity, 1);
        List<Visitor> visitors = new ArrayList<>();
        List<UserAccount> patients = new ArrayList<>();
        visitors.add(clinic.visitor());
        patients.add(clinic.patient());
        for (int i = 1; i < threads; i++) {
            UserAccount patient = account("c" + clinic.patient().getId() + "x" + i, "并发" + i, UserRole.PATIENT);
            Visitor visitor = new Visitor();
            visitor.setUserId(patient.getId());
            visitor.setName(patient.getRealName());
            visitor.setRelationship("本人");
            visitor.setChronicFlag(false);
            visitors.add(this.visitors.save(visitor));
            patients.add(patient);
        }

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            UserAccount patient = patients.get(i);
            Visitor visitor = visitors.get(i);
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await(10, TimeUnit.SECONDS);
                login(patient);
                try {
                    bookingService.book(new BookRequest(clinic.slots().get(0).getId(), visitor.getId(), null, List.of()));
                    return "OK";
                } catch (RuntimeException ex) {
                    return ex.getClass().getSimpleName() + ":" + ex.getMessage();
                }
            }));
        }
        assertTrue(ready.await(10, TimeUnit.SECONDS));
        start.countDown();
        List<String> results = new ArrayList<>();
        for (Future<String> future : futures) {
            results.add(future.get(30, TimeUnit.SECONDS));
        }
        pool.shutdown();
        long success = results.stream().filter("OK"::equals).count();
        assertEquals(capacity, success, String.join(" | ", results));
        int booked = slots.findById(clinic.slots().get(0).getId()).orElseThrow().getBookedCount();
        assertEquals(capacity, booked);
        assertTrue(booked >= 0);
        for (String result : results) {
            if (!"OK".equals(result)) {
                assertTrue(result.contains("号源已满"), result);
            }
        }
    }
}
