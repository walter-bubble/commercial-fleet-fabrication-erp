package com.JomeTech.jometech.controller;

import com.JomeTech.jometech.dto.request.EnrollEmployeePayrollRequest;
import com.JomeTech.jometech.dto.request.RegisterEmployeeRequest;
import com.JomeTech.jometech.dto.response.EmployeeResponse;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.service.EmployeeOnboardingService;
import com.JomeTech.jometech.util.CurrentUserProvider;
import com.walter.toolkit.security_starter.response.ApiResponse;
import com.walter.toolkit.security_starter.user.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/employees")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeOnboardingService employeeOnboardingService;
    private final CurrentUserProvider currentUserProvider;

    @PostMapping
    @PreAuthorize("hasRole('WORKSHOP_FOREMAN')")
    public ResponseEntity<ApiResponse<EmployeeResponse>> registerWorker(
            @Valid @RequestBody RegisterEmployeeRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser foreman = currentUserProvider.getCurrentUser(principal);
        // [CHANGED] Matched exact method name registerAndVerifyByForeman
        EmployeeResponse response = employeeOnboardingService.registerAndVerifiedByForeman(request, foreman);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Worker registered and sent to Finance for payroll enrollment", response));
    }

    // [ADDED] Paginated employee directory (supports ?activeOnly=true for Accountant payroll formulation)
    @GetMapping
    @PreAuthorize("hasAnyRole('WORKSHOP_FOREMAN', 'ACCOUNTANT', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Page<EmployeeResponse>>> getAllEmployees(
            @RequestParam(required = false) Boolean activeOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(ApiResponse.success(
                "Workers retrieved",
                employeeOnboardingService.getAllEmployees(activeOnly, pageable)
        ));
    }

    @GetMapping("/pending-payroll")
    @PreAuthorize("hasAnyRole('ACCOUNTANT', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<EmployeeResponse>>> getPendingPayrollEnrollment() {
        return ResponseEntity.ok(ApiResponse.success(
                "Workers awaiting payroll enrollment",
                employeeOnboardingService.getWorkersPendingPayrollEnrollment()
        ));
    }

    @PatchMapping("/{employeeId}/enroll-payroll")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<EmployeeResponse>> enrollWorkerInPayroll(
            @PathVariable UUID employeeId,
            @Valid @RequestBody EnrollEmployeePayrollRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser accountant = currentUserProvider.getCurrentUser(principal);
        EmployeeResponse response = employeeOnboardingService.enrollInPayrollByAccountant(employeeId, request, accountant);
        return ResponseEntity.ok(ApiResponse.success("Worker enrolled in payroll and activated", response));
    }
}
