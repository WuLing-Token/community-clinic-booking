package com.clinic.appointment.repo;

import com.clinic.appointment.domain.Visitor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VisitorRepository extends JpaRepository<Visitor, Long> {

    List<Visitor> findByUserIdOrderByIdAsc(Long userId);

    Optional<Visitor> findByIdAndUserId(Long id, Long userId);
}
