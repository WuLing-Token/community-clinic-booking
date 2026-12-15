package com.clinic.appointment.repo;

import com.clinic.appointment.domain.Department;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DepartmentRepository extends JpaRepository<Department, Long> {

    List<Department> findAllByOrderBySortOrderAscIdAsc();

    Optional<Department> findByCode(String code);

    List<Department> findByEnabledTrueOrderBySortOrderAscIdAsc();
}
