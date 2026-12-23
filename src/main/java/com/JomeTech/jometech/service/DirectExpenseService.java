package com.JomeTech.jometech.service;

import com.JomeTech.jometech.dto.request.AdminApprovalRequest;
import com.JomeTech.jometech.dto.request.DirectJobExpenseRequest;
import com.JomeTech.jometech.dto.response.DirectJobExpenseResponse;
import com.JomeTech.jometech.dto.response.PaymentMilestoneResponse;
import com.JomeTech.jometech.enums.ExpenseStatus;
import com.JomeTech.jometech.enums.PaymentStatus;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.model.BuildOrder;
import com.JomeTech.jometech.model.DirectJobExpense;
import com.JomeTech.jometech.model.RepairRequest;
import com.JomeTech.jometech.repository.*;
import com.walter.toolkit.security_starter.audit.Auditable;
import com.walter.toolkit.security_starter.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DirectExpenseService {
    private final DirectJobExpenseRepository directJobExpenseRepository;
    private final BuildOrderRepository buildOrderRepository;
    private final RepairRequestRepository repairRequestRepository;
    private final AppUserRepository appUserRepository;
    private final OrderPaymentMilestoneRepository paymentMilestoneRepository;
    private final PaymentProcessingService paymentProcessingService;
    private final CloudinaryStorageService cloudinaryStorageService;

    @Transactional(readOnly = true)
    public List<PaymentMilestoneResponse> getPendingEftVerifications() {
        return paymentMilestoneRepository
                .findByPaymentStatusOrderByCreatedAtDesc(PaymentStatus.PENDING_VERIFICATION)
                .stream()
                .map(paymentProcessingService::mapToResponse)
                .toList();
    }
    @Transactional
    @Auditable(action = "APPROVE_DIRECT_JOB_EXPENSE")
    public DirectJobExpenseResponse reviewExpenseBySuperAdmin(UUID expenseId, AdminApprovalRequest request, AppUser superAdmin) {
        DirectJobExpense expense = directJobExpenseRepository.findById(expenseId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "EXPENSE_NOT_FOUND", "Direct job expense not found"));

        if (expense.getStatus() != ExpenseStatus.PENDING_SUPER_ADMIN_APPROVAL) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATE", "Expense is not pending Super Admin approval");
        }

        if (Boolean.TRUE.equals(request.approved())) {
            expense.setStatus(ExpenseStatus.APPROVED);
            expense.setApprovedBySuperAdmin(superAdmin);
        } else {
            expense.setStatus(ExpenseStatus.REJECTED);
            expense.setRejectionReason(request.rejectionReason());
        }
        return mapToResponse(directJobExpenseRepository.save(expense));
    }

    @Transactional
    @Auditable(action = "RECORD_DIRECT_JOB_EXPENSE")
    public DirectJobExpenseResponse recordDirectJobExpense(DirectJobExpenseRequest request, MultipartFile receiptFile, AppUser accountant) {
        if (request.buildOrderId() == null && request.repairRequestId() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "JOB_REQUIRED", "Specify either a Build Order or Repair Request");
        }

        DirectJobExpense expense = new DirectJobExpense();

        if (request.buildOrderId() != null) {
            BuildOrder order = buildOrderRepository.findById(request.buildOrderId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Build order not found"));
            expense.setBuildOrder(order);
        }
        if (request.repairRequestId() != null) {
            RepairRequest repair = repairRequestRepository.findById(request.repairRequestId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REPAIR_NOT_FOUND", "Repair request not found"));
            expense.setRepairRequest(repair);
        }

        if (receiptFile != null && !receiptFile.isEmpty()) {
            expense.setReceiptUrl(cloudinaryStorageService.uploadFile(receiptFile, "expense-receipts"));
        }

        expense.setDescription(request.description().trim());
        expense.setAmount(request.amount());
        expense.setRecordedByAccountant(accountant);
        expense.setStatus(ExpenseStatus.PENDING_SUPER_ADMIN_APPROVAL);

        return mapToResponse(directJobExpenseRepository.save(expense));
    }
    public DirectJobExpenseResponse mapToResponse(DirectJobExpense e) {
        String jobRef = (e.getBuildOrder() != null)
                ? e.getBuildOrder().getOrderNumber()
                : (e.getRepairRequest() != null ? e.getRepairRequest().getRepairNumber() : null);

        return new DirectJobExpenseResponse(
                e.getId(),
                e.getBuildOrder() != null ? e.getBuildOrder().getId() : null,
                e.getRepairRequest() != null ? e.getRepairRequest().getId() : null,
                jobRef,
                e.getDescription(),
                e.getAmount(),
                e.getReceiptUrl(),
                e.getStatus().name(),
                e.getRecordedByAccountant() != null ? e.getRecordedByAccountant().getFullName() : null,
                e.getApprovedBySuperAdmin() != null ? e.getApprovedBySuperAdmin().getFullName() : null,
                e.getCreatedAt()
        );
    }
}
