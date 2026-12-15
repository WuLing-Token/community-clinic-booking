package com.clinic.appointment.web;

import com.clinic.appointment.domain.Doctor;
import com.clinic.appointment.domain.UserAccount;
import com.clinic.appointment.domain.Visitor;
import com.clinic.appointment.repo.DoctorRepository;
import com.clinic.appointment.repo.UserAccountRepository;
import com.clinic.appointment.repo.VisitorRepository;
import com.clinic.appointment.service.ClinicMaintenanceService;
import com.clinic.appointment.support.ClinicSpringTest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MainFlowTest extends ClinicSpringTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private UserAccountRepository userAccounts;
    @Autowired
    private DoctorRepository doctorRepository;
    @Autowired
    private VisitorRepository visitorRepository;
    @Autowired
    private ClinicMaintenanceService maintenanceService;

    @Test
    void patientCanBookPayCheckInAndDoctorCanFinish() throws Exception {
        String admin = token("admin", "admin123");
        UserAccount doctorUser = userAccounts.findByUsername("doctor_zhang").orElseThrow();
        Doctor doctor = doctorRepository.findByUserId(doctorUser.getId()).orElseThrow();
        UserAccount patient = userAccounts.findByUsername("patient_wang").orElseThrow();
        Visitor visitor = visitorRepository.findByUserIdOrderByIdAsc(patient.getId()).stream()
                .filter(row -> "王小明".equals(row.getName()))
                .findFirst()
                .orElseThrow();
        String patientToken = token("patient_wang", "patient123");

        JsonNode generated = read(mockMvc.perform(post("/api/admin/schedules/generate")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"doctorIds\":[" + doctor.getId() + "],\"startDate\":\"2026-12-16\",\"endDate\":\"2026-12-16\",\"publish\":true}"))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(0, generated.get("code").asInt());
        assertTrue(generated.get("data").get("createdSchedules").asInt()
                + generated.get("data").get("skipped").asInt() >= 1);

        JsonNode schedules = read(mockMvc.perform(get("/api/catalog/doctors/" + doctor.getId() + "/schedules")
                        .param("from", "2026-12-16")
                        .param("to", "2026-12-16")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isOk())
                .andReturn());
        JsonNode slotNodes = schedules.get("data").get(0).get("slots");
        assertTrue(slotNodes.size() >= 3);
        long slotA = slotNodes.get(0).get("id").asLong();
        long slotB = slotNodes.get(1).get("id").asLong();
        long slotC = slotNodes.get(2).get("id").asLong();

        JsonNode unpaid = book(patientToken, slotA, visitor.getId());
        assertEquals("UNPAID", unpaid.get("status").asText());
        long appointmentId = unpaid.get("id").asLong();
        JsonNode paid = read(mockMvc.perform(post("/api/patient/appointments/" + appointmentId + "/pay")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isOk())
                .andReturn()).get("data");
        assertEquals("BOOKED", paid.get("status").asText());
        assertEquals("PAID", paid.get("payStatus").asText());
        assertTrue(paid.get("chronicRevisit").asBoolean());

        JsonNode again = read(mockMvc.perform(post("/api/patient/appointments/" + appointmentId + "/pay")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isOk())
                .andReturn()).get("data");
        assertEquals("BOOKED", again.get("status").asText());

        JsonNode second = book(patientToken, slotB, visitor.getId());
        JsonNode cancelled = read(mockMvc.perform(post("/api/patient/appointments/" + second.get("id").asLong() + "/cancel")
                        .header("Authorization", "Bearer " + patientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"临时有事\"}"))
                .andExpect(status().isOk())
                .andReturn()).get("data");
        assertEquals("CANCELLED", cancelled.get("status").asText());
        assertEquals(0, slots.findById(slotB).orElseThrow().getBookedCount());

        JsonNode third = book(patientToken, slotC, visitor.getId());
        clock.setInstant(Instant.parse("2026-12-15T01:11:00Z"));
        assertTrue(maintenanceService.releaseExpiredUnpaid() >= 1);
        assertEquals("CANCELLED", appointmentsOf(third.get("id").asLong()).get("status").asText());
        assertEquals(0, slots.findById(slotC).orElseThrow().getBookedCount());

        clock.setInstant(Instant.parse("2026-12-16T00:10:00Z"));
        JsonNode checked = read(mockMvc.perform(post("/api/patient/appointments/" + appointmentId + "/check-in")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isOk())
                .andReturn()).get("data");
        assertEquals("CHECKED_IN", checked.get("status").asText());
        assertEquals(1, checked.get("queueNo").asInt());

        String doctorToken = token("doctor_zhang", "doctor123");
        JsonNode called = read(mockMvc.perform(post("/api/doctor/call-next")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn()).get("data");
        assertEquals("IN_VISIT", called.get("status").asText());
        assertEquals(appointmentId, called.get("id").asLong());

        JsonNode finished = read(mockMvc.perform(post("/api/doctor/complete")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"appointmentId\":" + appointmentId + ",\"diagnosis\":\"血压偏高，继续服药\"}"))
                .andExpect(status().isOk())
                .andReturn()).get("data");
        assertEquals("COMPLETED", finished.get("status").asText());
        assertEquals("2027-01-15", finished.get("followUpDate").asText());
        assertTrue(finished.get("chronicRevisit").asBoolean());

        JsonNode unread = read(mockMvc.perform(get("/api/patient/messages/unread-count")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isOk())
                .andReturn());
        assertTrue(unread.get("data").get("count").asInt() > 0);
    }

    private JsonNode book(String token, long slotId, long visitorId) throws Exception {
        return read(mockMvc.perform(post("/api/patient/appointments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slotId\":" + slotId + ",\"visitorId\":" + visitorId + ",\"symptomText\":\"头晕\",\"tags\":[\"高血压\"]}"))
                .andExpect(status().isOk())
                .andReturn()).get("data");
    }

    private JsonNode appointmentsOf(long id) throws Exception {
        String token = token("patient_wang", "patient123");
        return read(mockMvc.perform(get("/api/patient/appointments/" + id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn()).get("data");
    }

    private String token(String username, String password) throws Exception {
        JsonNode body = read(mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn());
        return body.get("data").get("token").asText();
    }

    private JsonNode read(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
