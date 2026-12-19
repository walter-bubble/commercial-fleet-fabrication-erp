package com.JomeTech.jometech.service;

import com.JomeTech.jometech.dto.request.DirectJobExpenseRequest;
import com.JomeTech.jometech.dto.response.DirectJobExpenseResponse;
import com.JomeTech.jometech.dto.response.PaymentMilestoneResponse;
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
    @Auditable(action = "RECORD_DIRECT_JOB_EXPENSE")
    public DirectJobExpenseResponse recordDirectJobExpense(DirectJobExpenseRequest request, MultipartFile receiptFile, AppUser accountant) {
        if (request.buildOrderId() == null && request.repairRequestId() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "JOB_REQUIRED", "Specify either a Build Order or Repair Request");
        }

        AppUser superAdmin = appUserRepository.findById(request.approvedBySuperAdminId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ADMIN_NOT_FOUND", "Approving Super Admin not found"));

        DirectJobExpense expense = new DirectJobExpense();
        String jobRef = null;

        if (request.buildOrderId() != null) {
            BuildOrder order = buildOrderRepository.findById(request.buildOrderId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Build order not found"));
            expense.setBuildOrder(order);
            jobRef = order.getOrderNumber();
        }
        if (request.repairRequestId() != null) {
            RepairRequest repair = repairRequestRepository.findById(request.repairRequestId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REPAIR_NOT_FOUND", "Repair request not found"));
            expense.setRepairRequest(repair);
            jobRef = repair.getRepairNumber();
        }

        if (receiptFile != null && !receiptFile.isEmpty()) {
            expense.setReceiptUrl(cloudinaryStorageService.uploadFile(receiptFile, "expense-receipts"));
        }

        expense.setDescription(request.description().trim());
        expense.setAmount(request.amount());
        expense.setRecordedByAccountant(accountant);
        expense.setApprovedBySuperAdmin(superAdmin);

        DirectJobExpense saved = directJobExpenseRepository.save(expense);
        return new DirectJobExpenseResponse(
                saved.getId(),
                saved.getBuildOrder() != null ? saved.getBuildOrder().getId() : null,
                saved.getRepairRequest() != null ? saved.getRepairRequest().getId() : null,
                jobRef,
                saved.getDescription(),
                saved.getAmount(),
                saved.getReceiptUrl(),
                accountant.getFullName(),
                superAdmin.getFullName(),
                saved.getCreatedAt()
        );
    }
}
