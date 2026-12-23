package com.JomeTech.jometech.service;

import com.JomeTech.jometech.enums.PaymentStatus;
import com.JomeTech.jometech.model.PayrollItem;
import com.JomeTech.jometech.repository.PayrollItemRepository;
import com.JomeTech.jometech.util.PayoutFailureClassifier;
import com.JomeTech.jometech.util.TextUtils;
import com.PaymentKit.config.core.PaymentResponse;
import com.PaymentKit.config.core.PaymentRouter;
import com.PaymentKit.config.core.PayoutRequest;
import com.PaymentKit.config.persistence.PaymentProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
@Slf4j
@Component
@RequiredArgsConstructor
public class PayrollPayoutExecutor {
    private final PayrollItemRepository payrollItemRepository;
    private final PaymentRouter paymentRouter;
    private final TransactionTemplate transactionTemplate;

    public void disburseSingleWorkerItem(UUID itemId, String batchNumber, String periodLabel) {
        record PayoutTarget(String referenceId, BigDecimal netPay, String phoneNumber) {}

        PayoutTarget target = transactionTemplate.execute(status -> {

            PayrollItem item = payrollItemRepository.findByIdForUpdate(itemId).orElseThrow();
            if (item.getPaymentStatus() == PaymentStatus.PAID || item.getPaymentStatus() == PaymentStatus.PROCESSING) {
                return null;
            }
            int nextAttempt = (item.getAttemptCount() == null ? 0 : item.getAttemptCount()) + 1;
            String ref = batchNumber + "-" + item.getId().toString().substring(0, 8) + "-A" + nextAttempt;

            item.setAttemptCount(nextAttempt);
            item.setPaymentStatus(PaymentStatus.PROCESSING);
            item.setProcessingStartedAt(Instant.now());
            item.setMpesaTransactionRef(ref);
            item.setFailureReason(null);
            payrollItemRepository.save(item);
            return new PayoutTarget(ref, item.getNetPay(), item.getEmployee().getPhoneNumber());
        });
        if (target == null) return;

        PaymentResponse response;
        try {
            response = paymentRouter.payout(new PayoutRequest(
                    PaymentProvider.MPESA, target.referenceId(), target.netPay(),
                    "KES", target.phoneNumber(), "Salary: " + periodLabel));
        } catch (Exception ex) {
            boolean maybeSent = PayoutFailureClassifier.mayHaveBeenSent(ex);
            log.error("Payroll payout {} {}: {}", target.referenceId(), maybeSent ? "UNCERTAIN" : "FAILED", ex.getMessage());
            transactionTemplate.executeWithoutResult(status -> {
                PayrollItem item = payrollItemRepository.findById(itemId).orElseThrow();
                if (item.getPaymentStatus() != PaymentStatus.PROCESSING) return;
                if (maybeSent) {

                    item.setFailureReason(TextUtils.truncate("UNCERTAIN - M-Pesa may have received this payout: " + ex.getMessage(), 500));
                } else {
                    item.setPaymentStatus(PaymentStatus.FAILED);
                    item.setProcessingStartedAt(null);
                    item.setFailureReason(TextUtils.truncate(ex.getMessage(), 500));
                }
                payrollItemRepository.save(item);
            });
            return;
        }

        if (response != null && response.referenceId() != null && !response.referenceId().equals(target.referenceId())) {
            transactionTemplate.executeWithoutResult(status -> {
                PayrollItem item = payrollItemRepository.findById(itemId).orElseThrow();
                item.setMpesaTransactionRef(response.referenceId());
                payrollItemRepository.save(item);
            });
        }
    }
}



