package com.JomeTech.jometech.controller;

import com.JomeTech.jometech.dto.request.*;
import com.JomeTech.jometech.dto.response.*;
import com.JomeTech.jometech.enums.PayrollStatus;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.repository.*;
import com.JomeTech.jometech.service.*;
import com.JomeTech.jometech.util.CurrentUserProvider;
import com.walter.toolkit.security_starter.response.ApiResponse;
import com.walter.toolkit.security_starter.user.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/finance")
@RequiredArgsConstructor
public class PayrollAndAnalyticsController {

    private final PayrollService payrollService;
    private final DirectExpenseService directExpenseService;
    private final ProfitMarginService profitMarginService;
    private final CurrentUserProvider currentUserProvider;

    @PostMapping("/payroll/batches")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<PayrollBatchResponse>> createPayrollBatch(
            @Valid @RequestBody CreatePayrollBatchRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser accountant = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Payroll batch submitted for Super Admin approval", payrollService.formulatePayrollBatch(request, accountant)));
    }

    @GetMapping("/payroll/batches")
    @PreAuthorize("hasAnyRole('ACCOUNTANT', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Page<PayrollBatchResponse>>> getPayrollBatches(
            @RequestParam(required = false) PayrollStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(ApiResponse.success("Payroll batches retrieved", payrollService.getPayrollBatches(status, pageable)));
    }

    @GetMapping("/payroll/batches/{batchId}")
    @PreAuthorize("hasAnyRole('ACCOUNTANT', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PayrollBatchResponse>> getPayrollBatchById(@PathVariable UUID batchId) {
        return ResponseEntity.ok(ApiResponse.success("Payroll batch details retrieved", payrollService.getPayrollBatchById(batchId)));
    }

    @PatchMapping("/payroll/batches/{batchId}/approve")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PayrollBatchResponse>> approvePayrollBatch(
            @PathVariable UUID batchId,
            @Valid @RequestBody AdminApprovalRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser superAdmin = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Payroll batch approval status updated", payrollService.reviewPayrollBySuperAdmin(batchId, request, superAdmin)));
    }

    @PostMapping("/payroll/batches/{batchId}/disburse")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<PayrollBatchResponse>> disbursePayrollBatch(
            @PathVariable UUID batchId,
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser accountant = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Salaries submitted for M-Pesa disbursement", payrollService.disbursePayrollBatch(batchId, accountant)));
    }

    @GetMapping("/payments/pending-eft")
    @PreAuthorize("hasAnyRole('ACCOUNTANT', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<PaymentMilestoneResponse>>> getPendingEftVerifications() {
        return ResponseEntity.ok(ApiResponse.success("Pending EFT slips retrieved", directExpenseService.getPendingEftVerifications()));
    }

    @PostMapping(value = "/direct-expenses", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<DirectJobExpenseResponse>> recordDirectJobExpense(
            @Valid @RequestPart("data") DirectJobExpenseRequest request,
            @RequestPart(value = "receipt", required = false) MultipartFile receiptFile,
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser accountant = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Direct job expense recorded", directExpenseService.recordDirectJobExpense(request, receiptFile, accountant)));
    }

    @PatchMapping("/direct-expenses/{expenseId}/approve")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<DirectJobExpenseResponse>> reviewDirectJobExpense(
            @PathVariable UUID expenseId,
            @Valid @RequestBody AdminApprovalRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser superAdmin = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.ok(ApiResponse.success(
                "Direct job expense approval status updated",
                directExpenseService.reviewExpenseBySuperAdmin(expenseId, request, superAdmin)
        ));
    }

    @GetMapping("/analytics/orders/{orderId}/margin")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<JobProfitMarginResponse>> getOrderProfitMargin(@PathVariable UUID orderId) {
        return ResponseEntity.ok(ApiResponse.success("Order profit margin calculated", profitMarginService.calculateBuildOrderMargin(orderId)));
    }

    @GetMapping("/analytics/repairs/{repairId}/margin")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<JobProfitMarginResponse>> getRepairProfitMargin(@PathVariable UUID repairId) {
        return ResponseEntity.ok(ApiResponse.success("Repair profit margin calculated", profitMarginService.calculateRepairMargin(repairId)));
    }

    @GetMapping("/analytics/summary")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<WorkshopFinancialSummaryResponse>> getWorkshopSummary() {
        return ResponseEntity.ok(ApiResponse.success("Workshop financial summary retrieved", profitMarginService.getWorkshopFinancialSummary()));
    }
    @PatchMapping("/payroll/items/{itemId}/mark-failed")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<PayrollBatchResponse>> markPayrollItemFailed(
            @PathVariable UUID itemId,
            @Valid @RequestBody MarkPayoutFailedRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                "Payroll item marked as failed after M-Pesa portal verification",
                payrollService.markPayrollItemFailed(itemId, request)));
    }

    @PatchMapping("/payroll/items/{itemId}/confirm-paid")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<PayrollBatchResponse>> confirmPayrollItemPaid(
            @PathVariable UUID itemId,
            @Valid @RequestBody ConfirmPayoutPaidRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                "Payroll item confirmed as paid",
                payrollService.confirmPayrollItemPaid(itemId, request)));
    }
}
