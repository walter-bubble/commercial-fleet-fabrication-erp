package com.JomeTech.jometech.controller;

import com.JomeTech.jometech.dto.request.AdminApprovalRequest;
import com.JomeTech.jometech.dto.request.CreatePayrollBatchRequest;
import com.JomeTech.jometech.dto.response.JobProfitMarginResponse;
import com.JomeTech.jometech.dto.response.WorkshopFinancialSummaryResponse;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.model.PayrollBatch;
import com.JomeTech.jometech.service.PayrollService;
import com.JomeTech.jometech.service.ProfitMarginService;
import com.JomeTech.jometech.util.CurrentUserProvider;
import com.walter.toolkit.security_starter.response.ApiResponse;
import com.walter.toolkit.security_starter.user.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/finance")
@RequiredArgsConstructor
public class PayrollAndAnalyticsController {

    private final PayrollService payrollService;
    private final ProfitMarginService profitMarginService;
    private final CurrentUserProvider currentUserProvider;

    @PostMapping("/payroll/batches")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<PayrollBatch>> createPayrollBatch(@Valid @RequestBody CreatePayrollBatchRequest request, @AuthenticationPrincipal CustomUserDetails principal) {
        AppUser accountant = currentUserProvider.getCurrentUser(principal);
        PayrollBatch batch = payrollService.formulatePayrollBatch(request, accountant);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Payroll batch submitted for Super Admin approval", batch));
    }

    @PatchMapping("/payroll/batches/{batchId}/approve")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PayrollBatch>> approvePayrollBatch(@PathVariable UUID batchId, @Valid @RequestBody AdminApprovalRequest request, @AuthenticationPrincipal CustomUserDetails principal) {
        AppUser superAdmin = currentUserProvider.getCurrentUser(principal);
        PayrollBatch batch = payrollService.reviewPayrollBySuperAdmin(batchId, request, superAdmin);
        return ResponseEntity.ok(ApiResponse.success("Payroll batch approval status updated", batch));
    }

    @PostMapping("/payroll/batches/{batchId}/disburse")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<PayrollBatch>> disbursePayrollBatch(@PathVariable UUID batchId, @AuthenticationPrincipal CustomUserDetails principal) {
        AppUser accountant = currentUserProvider.getCurrentUser(principal);
        PayrollBatch batch = payrollService.disbursePayrollBatch(batchId, accountant);
        return ResponseEntity.ok(ApiResponse.success("Salaries disbursed via M-Pesa", batch));
    }

    @GetMapping("/analytics/orders/{orderId}/margin")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<JobProfitMarginResponse>> getOrderProfitMargin(@PathVariable UUID orderId) {
        return ResponseEntity.ok(ApiResponse.success("Order profit margin calculated", profitMarginService.calculateBuildOrderMargin(orderId)));
    }

    @GetMapping("/analytics/summary")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<WorkshopFinancialSummaryResponse>> getWorkshopSummary() {
        return ResponseEntity.ok(ApiResponse.success("Workshop financial summary retrieved",
                profitMarginService.getWorkshopFinancialSummary()));
    }
}
