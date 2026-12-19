package com.JomeTech.jometech.service;

import com.JomeTech.jometech.dto.request.EnrollEmployeePayrollRequest;
import com.JomeTech.jometech.dto.request.RegisterEmployeeRequest;
import com.JomeTech.jometech.dto.response.EmployeeResponse;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.model.Employee;
import com.JomeTech.jometech.repository.EmployeeRepository;
import com.walter.toolkit.security_starter.audit.Auditable;
import com.walter.toolkit.security_starter.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;



import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class EmployeeOnboardingService {

    private final EmployeeRepository employeeRepository;

    @Transactional
    @Auditable(action = "REGISTER_WORKER")
    public EmployeeResponse registerAndVerifiedByForeman(RegisterEmployeeRequest request, AppUser foreman){
        if(employeeRepository.existsByNationalId(request.nationalId().trim())){
            throw new ApiException(HttpStatus.CONFLICT,"WORKER_ID_EXISTS","A worker with this National Id already exists");
        }
        if(employeeRepository.existsByPhoneNumber(request.phoneNumber().trim())){
            throw new ApiException(HttpStatus.CONFLICT,"WORKER_PHONE_EXISTS","A worker with this phone number already exists");
        }
        Employee employee = new Employee();
        employee.setFullName(request.fullName().trim());
        employee.setNationalId(request.nationalId().trim());
        employee.setPhoneNumber(request.phoneNumber().trim());
        employee.setJobTitle(request.jobTitle().trim());
        employee.setEmploymentType(request.employmentType());
        employee.setVerifiedByForeman(true);
        employee.setEnrolledInPayroll(false);
        employee.setHiredByForeman(foreman);
        return mapToResponse(employeeRepository.save(employee));
    }

    @Transactional
    @Auditable(action = "ENROLL_WORKER_PAYROLL")
    public EmployeeResponse enrollInPayrollByAccountant(UUID employeeId, EnrollEmployeePayrollRequest request,AppUser accountant){
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(()-> new ApiException(HttpStatus.NOT_FOUND,"EMPLOYEE_NOT_FOUND","Worker record not found"));
        if(!employee.isVerifiedByForeman()){
            throw new ApiException(HttpStatus.BAD_REQUEST,"NOT_VERIFIED_BY_FOREMAN","Worker must be verified by foreman first");
        }
        employee.setBasePayRate(request.basePayRate());
        employee.setEnrolledInPayroll(true);
        employee.setActive(true);
        employee.setEnrolledByAccountant(accountant);
        return mapToResponse(employeeRepository.save(employee));
    }

    @Transactional(readOnly = true)
    public List<EmployeeResponse> getWorkersPendingPayrollEnrollment(){
        return employeeRepository.findByVerifiedByForemanTrueAndEnrolledInPayrollFalse()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }
    @Transactional(readOnly = true)
    public Page<EmployeeResponse> getAllEmployees(Boolean activeOnly, Pageable pageable) {
        Page<Employee> page = Boolean.TRUE.equals(activeOnly)
                ? employeeRepository.findByActiveTrue(pageable)
                : employeeRepository.findAll(pageable);
        return page.map(this::mapToResponse);
    }

    public EmployeeResponse mapToResponse(Employee e){
        return new EmployeeResponse(
                e.getId(),
                e.getFullName(),
                e.getNationalId(),
                e.getPhoneNumber(),
                e.getJobTitle(),
                e.getEmploymentType(),
                e.getBasePayRate(),
                e.isVerifiedByForeman(),
                e.isEnrolledInPayroll(),
                e.isActive(),
                e.getCreatedAt()
        );
    }
}
