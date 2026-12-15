package com.clinic.appointment.repo;

import com.clinic.appointment.domain.TriageRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TriageRuleRepository extends JpaRepository<TriageRule, Long> {

    List<TriageRule> findAllByOrderByIdAsc();

    List<TriageRule> findByEnabledTrueOrderByWeightDesc();
}
