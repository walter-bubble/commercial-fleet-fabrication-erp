package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.model.Employee;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;


import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EmployeeRepository extends JpaRepository<Employee, UUID> {

    Optional<Employee>findByNationalId(String nationalId);

    boolean existsByNationalId(String nationalId);

    boolean existsByPhoneNumber(String phoneNumber);

    List<Employee>findByVerifiedByForemanTrueAndEnrolledInPayrollFalse();

    List<Employee>findByActiveTrue();

    List<Employee>findAllByOrderByCreatedAtDesc();

    Page<Employee> findAll(Pageable pageable);

    Page<Employee> findByActiveTrue(Pageable pageable);
}
