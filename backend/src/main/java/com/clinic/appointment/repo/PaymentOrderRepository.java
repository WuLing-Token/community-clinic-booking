package com.clinic.appointment.repo;

import com.clinic.appointment.domain.PaymentOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentOrderRepository extends JpaRepository<PaymentOrder, Long> {

    Optional<PaymentOrder> findByAppointmentId(Long appointmentId);
}
