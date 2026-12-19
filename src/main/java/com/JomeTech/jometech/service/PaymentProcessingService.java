package com.JomeTech.jometech.service;

import com.JomeTech.jometech.dto.request.InitiateMpesaPaymentRequest;
import com.JomeTech.jometech.dto.request.VerifyEftPaymentRequest;
import com.JomeTech.jometech.enums.OrderStatus;
import com.JomeTech.jometech.enums.PaymentMethod;
import com.JomeTech.jometech.enums.PaymentStatus;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.model.BuildOrder;
import com.JomeTech.jometech.model.OrderPaymentMilestone;
import com.JomeTech.jometech.repository.BuildOrderRepository;
import com.JomeTech.jometech.repository.OrderPaymentMilestoneRepository;
import com.PaymentKit.config.core.ChargeRequest;
import com.PaymentKit.config.core.PaymentEvent;
import com.PaymentKit.config.core.PaymentRouter;
import com.PaymentKit.config.persistence.PaymentProvider;
import com.walter.toolkit.security_starter.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentProcessingService {

    private final OrderPaymentMilestoneRepository milestoneRepository;
    private final BuildOrderRepository buildOrderRepository;
    private final PaymentRouter paymentRouter;
    private final CloudinaryStorageService cloudinaryStorageService;

    @Transactional
    public OrderPaymentMilestone initiateMpesaStkPush(InitiateMpesaPaymentRequest request) {
        OrderPaymentMilestone milestone = milestoneRepository.findById(request.milestoneId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MILESTONE_NOT_FOUND", "Payment milestone not found"));

        if (milestone.getPaymentStatus() == PaymentStatus.PAID) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ALREADY_PAID", "This milestone has already been paid");
        }

        BigDecimal balanceDue = milestone.getAmountDue().subtract(milestone.getAmountPaid());
        String reference = (milestone.getBuildOrder() != null)
                ? milestone.getBuildOrder().getOrderNumber()
                : milestone.getRepairRequest().getRepairNumber();

        ChargeRequest chargeRequest = new ChargeRequest(
                PaymentProvider.MPESA,
                reference,
                balanceDue,
                "KES",
                request.mpesaPhoneNumber().trim(),
                "JOME-TECH " + milestone.getMilestoneName()
        );

        var chargeResponse = paymentRouter.charge(chargeRequest);
        milestone.setPaymentMethod(PaymentMethod.MPESA);
        milestone.setTransactionReference(chargeResponse.referenceId());

        return milestoneRepository.save(milestone);
    }

    @EventListener
    @Transactional
    public void onPaymentEvent(PaymentEvent event) {
        if (event.referenceId() == null) {
            return;
        }
        milestoneRepository.findByTransactionReference(event.referenceId()).ifPresent(milestone -> {
            if ("SUCCESS".equalsIgnoreCase(event.status().name())) {
                milestone.setAmountPaid(milestone.getAmountDue());
                milestone.setPaymentStatus(PaymentStatus.PAID);
                milestone.setPaidAt(Instant.now());
                milestoneRepository.save(milestone);
                refreshOrderStatusAfterPayment(milestone);
            } else if ("FAILED".equalsIgnoreCase(event.status().name())) {
                milestone.setPaymentStatus(PaymentStatus.FAILED);
                milestoneRepository.save(milestone);
            }
        });
    }

    @Transactional
    public OrderPaymentMilestone uploadBankEftSlip(UUID milestoneId, String bankReference, MultipartFile slipFile) {
        OrderPaymentMilestone milestone = milestoneRepository.findById(milestoneId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MILESTONE_NOT_FOUND", "Payment milestone not found"));

        String slipUrl = cloudinaryStorageService.uploadFile(slipFile, "eft-slips");
        milestone.setPaymentMethod(PaymentMethod.BANK_EFT_SLIP);
        milestone.setTransactionReference(bankReference.trim());
        milestone.setEftSlipUrl(slipUrl);
        milestone.setPaymentStatus(PaymentStatus.PENDING_VERIFICATION);

        return milestoneRepository.save(milestone);
    }

    @Transactional
    public OrderPaymentMilestone verifyBankEftPayment(UUID milestoneId, VerifyEftPaymentRequest request, AppUser accountant) {
        OrderPaymentMilestone milestone = milestoneRepository.findById(milestoneId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MILESTONE_NOT_FOUND", "Payment milestone not found"));

        if (Boolean.TRUE.equals(request.approved())) {
            BigDecimal paid = (request.verifiedAmount() != null) ? request.verifiedAmount() : milestone.getAmountDue();
            milestone.setAmountPaid(paid);
            milestone.setTransactionReference(request.bankReference().trim());
            milestone.setPaymentStatus(PaymentStatus.PAID);
            milestone.setVerifiedByAccountant(accountant);
            milestone.setPaidAt(Instant.now());
            milestoneRepository.save(milestone);
            refreshOrderStatusAfterPayment(milestone);
        } else {
            milestone.setPaymentStatus(PaymentStatus.REJECTED);
            milestone.setVerifiedByAccountant(accountant);
            milestoneRepository.save(milestone);
        }

        return milestone;
    }

    private void refreshOrderStatusAfterPayment(OrderPaymentMilestone milestone) {
        BuildOrder order = milestone.getBuildOrder();
        if (order == null) {
            return;
        }
        BigDecimal totalPaid = milestoneRepository.sumPaidAmountByBuildOrderId(order.getId());
        if (order.getStatus() == OrderStatus.AWAITING_DEPOSIT && totalPaid.compareTo(BigDecimal.ZERO) > 0) {
            order.setStatus(OrderStatus.DEPOSIT_PAID);
            buildOrderRepository.save(order);
        } else if (order.getStatus() == OrderStatus.COMPLETED_AWAITING_BALANCE
                && totalPaid.compareTo(order.getTotalQuotedAmount()) >= 0) {
            order.setStatus(OrderStatus.READY_FOR_RELEASE);
            buildOrderRepository.save(order);
        }
    }
}
