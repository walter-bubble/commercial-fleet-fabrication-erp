package com.JomeTech.jometech.service;
import com.JomeTech.jometech.dto.request.*;
import com.JomeTech.jometech.dto.response.PayrollBatchResponse;
import com.JomeTech.jometech.dto.response.PayrollItemResponse;
import com.JomeTech.jometech.enums.EmploymentType;
import com.JomeTech.jometech.enums.PaymentStatus;
import com.JomeTech.jometech.enums.PayrollStatus;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.model.Employee;
import com.JomeTech.jometech.model.PayrollBatch;
import com.JomeTech.jometech.model.PayrollItem;
import com.JomeTech.jometech.repository.EmployeeRepository;
import com.JomeTech.jometech.repository.PayrollBatchRepository;
import com.JomeTech.jometech.repository.PayrollItemRepository;
import com.JomeTech.jometech.util.PayoutGuards;
import com.JomeTech.jometech.util.PayoutReferences;
import com.JomeTech.jometech.util.TextUtils;
import com.PaymentKit.config.core.PaymentEvent;
import com.PaymentKit.config.core.PaymentRouter;
import com.PaymentKit.config.persistence.TransactionStatus;
import com.walter.toolkit.security_starter.audit.Auditable;
import com.walter.toolkit.security_starter.exception.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
@Slf4j
@Service
@RequiredArgsConstructor
public class PayrollService {

    private final PayrollBatchRepository payrollBatchRepository;
    private final EmployeeRepository employeeRepository;
    private final PayrollItemRepository payrollItemRepository;
    private final PaymentRouter paymentRouter;
    private final PayrollPayoutExecutor payoutExecutor;
    private final TransactionTemplate transactionTemplate;

    @Value("${app.payout.mark-failed-after-minutes:30}")
    private long markFailedAfterMinutes;

    private static final SecureRandom RANDOM = new SecureRandom();

    @Transactional
    @Auditable(action = "FORMULATE_PAYROLL_BATCH")
    public PayrollBatchResponse formulatePayrollBatch(CreatePayrollBatchRequest request, AppUser accountant) {
        PayrollBatch batch = new PayrollBatch();
        batch.setBatchNumber(generateUniqueBatchNumber());
        batch.setPeriodLabel(request.periodLabel().trim());
        batch.setPeriodStart(request.periodStart());
        batch.setPeriodEnd(request.periodEnd());
        batch.setFormulatedByAccountant(accountant);
        batch.setStatus(PayrollStatus.PENDING_SUPER_ADMIN_APPROVAL);

        BigDecimal totalGross = BigDecimal.ZERO;
        BigDecimal totalDeductions = BigDecimal.ZERO;
        BigDecimal totalNet = BigDecimal.ZERO;

        for (PayrollItemInput input : request.items()) {
            Employee employee = employeeRepository.findById(input.employeeId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "EMPLOYEE_NOT_FOUND", "Worker not found"));

            if (!employee.isActive() || !employee.isEnrolledInPayroll()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INACTIVE_WORKER", "Worker " + employee.getFullName() + " is not active in payroll");
            }

            BigDecimal grossPay;
            if (employee.getEmploymentType() == EmploymentType.CASUAL_DAILY) {
                int days = (input.daysWorked() != null && input.daysWorked() > 0) ? input.daysWorked() : 1;
                grossPay = employee.getBasePayRate().multiply(BigDecimal.valueOf(days));
            } else {
                grossPay = employee.getBasePayRate();
            }

            BigDecimal netPay = grossPay
                    .add(input.allowancesOrOvertime())
                    .subtract(input.deductions());

            if (netPay.compareTo(BigDecimal.ZERO) < 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "NEGATIVE_NET_PAY", "Net pay cannot be negative for " + employee.getFullName());
            }

            PayrollItem item = new PayrollItem();
            item.setPayrollBatch(batch);
            item.setEmployee(employee);
            item.setDaysWorked(input.daysWorked());
            item.setGrossPay(grossPay);
            item.setAllowancesOrOvertime(input.allowancesOrOvertime());
            item.setDeductions(input.deductions());
            item.setNetPay(netPay);
            item.setPaymentStatus(PaymentStatus.PENDING);

            batch.getItems().add(item);

            totalGross = totalGross.add(grossPay).add(input.allowancesOrOvertime());
            totalDeductions = totalDeductions.add(input.deductions());
            totalNet = totalNet.add(netPay);
        }

        batch.setTotalGrossAmount(totalGross);
        batch.setTotalDeduction(totalDeductions);
        batch.setTotalNetPayout(totalNet);

        return mapToResponse(payrollBatchRepository.save(batch));
    }

    @Transactional
    @Auditable(action = "APPROVE_PAYROLL_BATCH")
    public PayrollBatchResponse reviewPayrollBySuperAdmin(UUID batchId, AdminApprovalRequest request, AppUser superAdmin) {
        PayrollBatch batch = payrollBatchRepository.findById(batchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BATCH_NOT_FOUND", "Payroll batch not found"));

        if (batch.getStatus() != PayrollStatus.PENDING_SUPER_ADMIN_APPROVAL) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATE", "Payroll batch is not pending Super Admin approval");
        }

        if (Boolean.TRUE.equals(request.approved())) {
            batch.setStatus(PayrollStatus.APPROVED);
            batch.setApprovedBySuperAdmin(superAdmin);
            batch.setApprovedAt(Instant.now());
        } else {
            batch.setStatus(PayrollStatus.REJECTED);
            batch.setRejectionReason(request.rejectionReason());
        }

        return mapToResponse(payrollBatchRepository.save(batch));
    }

    @Auditable(action = "DISBURSE_PAYROLL_BATCH")
    public PayrollBatchResponse disbursePayrollBatch(UUID batchId, AppUser accountant) {
        // [ADDED] Step 1: Read batch header & lazy item IDs inside a short transaction
        record BatchWork(String batchNumber, String periodLabel, List<UUID> itemIdsToPay) {}

        BatchWork work = transactionTemplate.execute(status -> {
            PayrollBatch batch = payrollBatchRepository.findById(batchId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BATCH_NOT_FOUND", "Payroll batch not found"));

            if (batch.getStatus() != PayrollStatus.APPROVED || batch.getApprovedBySuperAdmin() == null) {
                throw new ApiException(
                        HttpStatus.FORBIDDEN, "SUPER_ADMIN_APPROVAL_REQUIRED", "Unauthorized payroll disbursement: Super Admin approval is mandatory");
            }

            List<UUID> ids = batch.getItems().stream()
                    .filter(i -> i.getPaymentStatus() == PaymentStatus.PENDING || i.getPaymentStatus() == PaymentStatus.FAILED)
                    .map(PayrollItem::getId)
                    .toList();

            return new BatchWork(batch.getBatchNumber(), batch.getPeriodLabel(), ids);
        });

        // [CHANGED] Step 2: Execute each worker payout outside any outer transaction
        for (UUID itemId : work.itemIdsToPay()) {
            payoutExecutor.disburseSingleWorkerItem(itemId, work.batchNumber(), work.periodLabel());
        }

        // [CHANGED] Step 3: Reload fresh batch, save refreshedBatch (not stale batch), and finalize DISBURSED if complete
        return transactionTemplate.execute(status -> {
            PayrollBatch refreshedBatch = payrollBatchRepository.findByIdForUpdate(batchId).orElseThrow();
            refreshedBatch.setDisbursedByAccountant(accountant);
            refreshedBatch.setDisbursedAt(Instant.now());
            updateBatchDisbursedStatusIfAllPaid(refreshedBatch);
            return mapToResponse(payrollBatchRepository.save(refreshedBatch));
        });
    }

    @EventListener
    @Transactional
    public void onB2CPayoutResult(PaymentEvent event) {
        String ref = event.referenceId();
        if (ref == null) return;
        if (event.status() != TransactionStatus.COMPLETED && event.status() != TransactionStatus.FAILED) return;

        Optional<PayrollItem> current = payrollItemRepository.findByMpesaTransactionRef(ref);
        if (current.isPresent()) {
            applyPayoutResult(current.get(), event, true);
            return;
        }
        // Late callback for an earlier attempt (-A1) after a retry (-A2)
        String base = PayoutReferences.baseOf(ref);
        if (base != null) {
            payrollItemRepository.findFirstByMpesaTransactionRefStartingWith(base + "-A")
                    .ifPresent(item -> applyPayoutResult(item, event, false));
        }
    }

    private void applyPayoutResult(PayrollItem found, PaymentEvent event, boolean currentAttempt) {
        PayrollItem item = payrollItemRepository.findByIdForUpdate(found.getId()).orElse(found);
        String ref = event.referenceId();

        if (event.status() == TransactionStatus.COMPLETED) {
            if (item.getPaymentStatus() == PaymentStatus.PAID) {
                if (!ref.equals(item.getMpesaTransactionRef())) {   // a second attempt also paid
                    log.error("DUPLICATE PAYOUT for payroll item {}: {} completed after {}",
                            item.getId(), ref, item.getMpesaTransactionRef());
                    item.setFailureReason(TextUtils.truncate("DUPLICATE PAYOUT: " + ref + " also completed (receipt "
                            + event.providerReceiptNumber() + "). Reverse one payment in M-Pesa.", 500));
                    payrollItemRepository.save(item);
                }
                return;
            }
            item.setPaymentStatus(PaymentStatus.PAID);
            item.setMpesaTransactionRef(ref);   // keep the attempt that actually paid
            item.setProcessingStartedAt(null);
            item.setFailureReason(currentAttempt ? null : TextUtils.truncate(
                    "Paid by earlier attempt " + ref + " (receipt " + event.providerReceiptNumber() + ")", 500));
        } else {
            if (!currentAttempt || item.getPaymentStatus() == PaymentStatus.PAID) return;   // stale failure
            item.setPaymentStatus(PaymentStatus.FAILED);
            item.setProcessingStartedAt(null);
            item.setFailureReason(TextUtils.truncate(event.failureReason(), 500));
        }
        payrollItemRepository.saveAndFlush(item);

        PayrollBatch lockedBatch = payrollBatchRepository.findByIdForUpdate(item.getPayrollBatch().getId()).orElseThrow();
        if (updateBatchDisbursedStatusIfAllPaid(lockedBatch)) {
            payrollBatchRepository.save(lockedBatch);
        }
    }

    @Transactional
    @Auditable(action = "MARK_PAYROLL_ITEM_FAILED")
    public PayrollBatchResponse markPayrollItemFailed(UUID itemId, MarkPayoutFailedRequest request) {
        PayrollItem item = payrollItemRepository.findByIdForUpdate(itemId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PAYROLL_ITEM_NOT_FOUND", "Payroll item not found"));

        if (item.getPaymentStatus() != PaymentStatus.PROCESSING) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATE", "Only payroll items stuck in PROCESSING can be marked failed");
        }
        PayoutGuards.requireMinimumWait(item.getProcessingStartedAt(), markFailedAfterMinutes);

        item.setPaymentStatus(PaymentStatus.FAILED);          // <-- the line that was missing
        item.setProcessingStartedAt(null);
        item.setFailureReason(TextUtils.truncate(
                "Marked failed (confirmed not paid in M-Pesa): " + request.reason(), 500));
        payrollItemRepository.save(item);
        return mapToResponse(item.getPayrollBatch());
    }

    @Transactional
    @Auditable(action = "CONFIRM_PAYROLL_ITEM_PAID")
    public PayrollBatchResponse confirmPayrollItemPaid(UUID itemId, ConfirmPayoutPaidRequest request) {
        PayrollItem item = payrollItemRepository.findByIdForUpdate(itemId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PAYROLL_ITEM_NOT_FOUND", "Payroll item not found"));

        if (item.getPaymentStatus() != PaymentStatus.PROCESSING && item.getPaymentStatus() != PaymentStatus.FAILED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATE", "Only PROCESSING or FAILED items can be confirmed as paid");
        }
        item.setPaymentStatus(PaymentStatus.PAID);
        item.setProcessingStartedAt(null);
        item.setFailureReason(TextUtils.truncate(
                "Manually confirmed paid. M-Pesa receipt " + request.mpesaReceiptNumber().toUpperCase(), 500));
        payrollItemRepository.saveAndFlush(item);

        PayrollBatch lockedBatch = payrollBatchRepository.findByIdForUpdate(item.getPayrollBatch().getId()).orElseThrow();
        if (updateBatchDisbursedStatusIfAllPaid(lockedBatch)) {
            payrollBatchRepository.save(lockedBatch);
        }
        return mapToResponse(lockedBatch);
    }
    // [ADDED] Helper to mark batch DISBURSED when no items remain PENDING, PROCESSING, or FAILED
    private boolean updateBatchDisbursedStatusIfAllPaid(PayrollBatch batch) {
        boolean allPaid = !batch.getItems().isEmpty() && batch.getItems().stream()
                .allMatch(i -> i.getPaymentStatus() == PaymentStatus.PAID);
        if (allPaid && batch.getStatus() != PayrollStatus.DISBURSED) {
            batch.setStatus(PayrollStatus.DISBURSED);
            return true;
        }
        return false;
    }

    @Transactional(readOnly = true)
    public Page<PayrollBatchResponse> getPayrollBatches(PayrollStatus status, Pageable pageable) {
        Page<PayrollBatch> page = (status != null)
                ? payrollBatchRepository.findByStatus(status, pageable)
                : payrollBatchRepository.findAll(pageable);
        return page.map(this::mapToResponse);
    }
    @Transactional(readOnly = true)
    public PayrollBatchResponse getPayrollBatchById(UUID batchId) {
        PayrollBatch batch = payrollBatchRepository.findById(batchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BATCH_NOT_FOUND", "Payroll batch not found"));
        return mapToResponse(batch);
    }
    public PayrollBatchResponse mapToResponse(PayrollBatch b) {
        List itemResponses = b.getItems().stream()
                .map(i -> new PayrollItemResponse(
                        i.getId(),
                        i.getEmployee().getId(),
                        i.getEmployee().getFullName(),
                        i.getEmployee().getNationalId(),
                        i.getEmployee().getPhoneNumber(),
                        i.getEmployee().getJobTitle(),
                        i.getDaysWorked(),
                        i.getGrossPay(),
                        i.getAllowancesOrOvertime(),
                        i.getDeductions(),
                        i.getNetPay(),
                        i.getPaymentStatus().name(),
                        i.getMpesaTransactionRef(),
                        i.getFailureReason(),
                        i.getProcessingStartedAt()
                ))
                .toList();
        return new PayrollBatchResponse(
                b.getId(),
                b.getBatchNumber(),
                b.getPeriodLabel(),
                b.getPeriodStart(),
                b.getPeriodEnd(),
                b.getTotalGrossAmount(),
                b.getTotalDeduction(),
                b.getTotalNetPayout(),
                b.getStatus().name(),
                b.getRejectionReason(),
                b.getFormulatedByAccountant() != null ? b.getFormulatedByAccountant().getFullName() : null,
                b.getApprovedBySuperAdmin() != null ? b.getApprovedBySuperAdmin().getFullName() : null,
                itemResponses,
                b.getCreatedAt(),
                b.getApprovedAt(),
                b.getDisbursedAt()
        );
    }
    private String generateUniqueBatchNumber() {
        String datePart = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String candidate;
        do {
            candidate = "JOM-PAY-" + datePart + "-" + String.format("%04d", RANDOM.nextInt(10000));
        } while (payrollBatchRepository.existsByBatchNumber(candidate));
        return candidate;
    }
}


