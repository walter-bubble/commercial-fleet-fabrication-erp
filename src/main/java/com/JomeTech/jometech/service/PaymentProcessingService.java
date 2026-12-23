package com.JomeTech.jometech.service;

import com.JomeTech.jometech.dto.request.InitiateMpesaPaymentRequest;
import com.JomeTech.jometech.dto.request.VerifyEftPaymentRequest;
import com.JomeTech.jometech.dto.response.PaymentMilestoneResponse;
import com.JomeTech.jometech.enums.OrderStatus;
import com.JomeTech.jometech.enums.PaymentMethod;
import com.JomeTech.jometech.enums.PaymentStatus;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.model.BuildOrder;
import com.JomeTech.jometech.model.OrderPaymentMilestone;
import com.JomeTech.jometech.model.RepairRequest;
import com.JomeTech.jometech.repository.BuildOrderRepository;
import com.JomeTech.jometech.repository.OrderPaymentMilestoneRepository;
import com.JomeTech.jometech.repository.RepairRequestRepository;
import com.PaymentKit.config.core.ChargeRequest;
import com.PaymentKit.config.core.PaymentEvent;
import com.PaymentKit.config.core.PaymentRouter;
import com.PaymentKit.config.persistence.PaymentProvider;
import com.PaymentKit.config.persistence.TransactionStatus;
import com.walter.toolkit.security_starter.audit.Auditable;
import com.walter.toolkit.security_starter.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentProcessingService {

    private final OrderPaymentMilestoneRepository milestoneRepository;
    private final BuildOrderRepository buildOrderRepository;
    private final RepairRequestRepository repairRequestRepository;
    private final PaymentRouter paymentRouter;
    private final CloudinaryStorageService cloudinaryStorageService;

    @Transactional
    @Auditable(action = "INITIATE_MPESA_STK")
    public PaymentMilestoneResponse initiateMpesaStkPush(InitiateMpesaPaymentRequest request,AppUser client) {
        OrderPaymentMilestone milestone = milestoneRepository.findById(request.milestoneId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MILESTONE_NOT_FOUND", "Payment milestone not found"));
        enforceMilestoneOwnership(milestone, client);
        if (milestone.getPaymentStatus() == PaymentStatus.PAID) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ALREADY_PAID", "This milestone has already been paid");
        }
        if (milestone.getPaymentStatus() == PaymentStatus.PROCESSING) {
            boolean isStale = milestone.getProcessingStartedAt() != null
                    && milestone.getProcessingStartedAt().isBefore(Instant.now().minus(5, ChronoUnit.MINUTES));
            if (!isStale) {
                throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_IN_PROGRESS", "An M-Pesa prompt is already active for this milestone. Please wait 5 minutes before retrying.");
            }
        }

        BigDecimal balanceDue = milestone.getAmountDue().subtract(milestone.getAmountPaid());
        if (balanceDue.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ZERO_BALANCE", "No remaining balance on this milestone");
        }
        String uniqueAttemptRef = milestone.getId().toString().substring(0, 8) + "-" + System.currentTimeMillis();


        ChargeRequest chargeRequest = new ChargeRequest(
                PaymentProvider.MPESA,
                uniqueAttemptRef,
                balanceDue,
                "KES",
                request.mpesaPhoneNumber().trim(),
                "JOME-TECH " + milestone.getMilestoneName()
        );

        var chargeResponse = paymentRouter.charge(chargeRequest);
        milestone.setPaymentMethod(PaymentMethod.MPESA);
        milestone.setPaymentStatus(PaymentStatus.PROCESSING);
        milestone.setProcessingStartedAt(Instant.now());
        milestone.setTransactionReference(chargeResponse.referenceId());

        return mapToResponse(milestoneRepository.save(milestone));
    }

    @EventListener
    @Transactional
    public void onPaymentEvent(PaymentEvent event) {
        if (event.referenceId() == null) {
            return;
        }
        milestoneRepository.findByTransactionReference(event.referenceId()).ifPresent(milestone -> {
            if (milestone.getPaymentStatus() == PaymentStatus.PAID) {
                return;
            }
            if (event.status() == TransactionStatus.COMPLETED) {
                BigDecimal reportedAmount = (event.amount() != null) ? event.amount() : milestone.getAmountDue();
                BigDecimal newTotalPaid = milestone.getAmountPaid().add(reportedAmount);
                milestone.setAmountPaid(newTotalPaid);
                milestone.setProcessingStartedAt(null);

                if (newTotalPaid.compareTo(milestone.getAmountDue()) >= 0) {
                    milestone.setPaymentStatus(PaymentStatus.PAID);
                    milestone.setPaidAt(Instant.now());
                } else {
                    milestone.setPaymentStatus(PaymentStatus.PENDING);
                }
                milestoneRepository.save(milestone);
                refreshJobStatusAfterPayment(milestone);
            } else if (event.status() == TransactionStatus.FAILED) {
                milestone.setPaymentStatus(PaymentStatus.FAILED);
                milestone.setProcessingStartedAt(null);
                milestoneRepository.save(milestone);
            }
        });
    }

    @Transactional
    @Auditable(action = "UPLOAD_EFT_SLIP")
    public PaymentMilestoneResponse uploadBankEftSlip(UUID milestoneId, String bankReference, MultipartFile slipFile,AppUser client) {
        OrderPaymentMilestone milestone = milestoneRepository.findById(milestoneId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MILESTONE_NOT_FOUND", "Payment milestone not found"));
        enforceMilestoneOwnership(milestone, client);
        if (milestone.getPaymentStatus() == PaymentStatus.PAID) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ALREADY_PAID", "Cannot upload a slip for an already paid milestone");
        }
        String slipUrl = cloudinaryStorageService.uploadFile(slipFile, "eft-slips");
        milestone.setPaymentMethod(PaymentMethod.BANK_EFT_SLIP);
        milestone.setTransactionReference(bankReference.trim());
        milestone.setEftSlipUrl(slipUrl);
        milestone.setPaymentStatus(PaymentStatus.PENDING_VERIFICATION);

        return mapToResponse(milestoneRepository.save(milestone));
    }

    @Transactional
    @Auditable(action = "VERIFY_EFT_SLIP")
    public PaymentMilestoneResponse verifyBankEftPayment(UUID milestoneId, VerifyEftPaymentRequest request, AppUser accountant) {
        OrderPaymentMilestone milestone = milestoneRepository.findById(milestoneId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MILESTONE_NOT_FOUND", "Payment milestone not found"));

        if (milestone.getPaymentStatus() != PaymentStatus.PENDING_VERIFICATION) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "NOT_PENDING_VERIFICATION", "Only milestones in PENDING_VERIFICATION state can be verified");
        }

        if (Boolean.TRUE.equals(request.approved())) {
            BigDecimal verified = (request.verifiedAmount() != null) ? request.verifiedAmount() : milestone.getAmountDue();
            BigDecimal newTotalPaid = milestone.getAmountPaid().add(verified);
            milestone.setAmountPaid(newTotalPaid);
            milestone.setTransactionReference(request.bankReference().trim());
            milestone.setVerifiedByAccountant(accountant);


            if (newTotalPaid.compareTo(milestone.getAmountDue()) >= 0) {
                milestone.setPaymentStatus(PaymentStatus.PAID);
                milestone.setPaidAt(Instant.now());
            } else {
                milestone.setPaymentStatus(PaymentStatus.PENDING);
            }
            milestoneRepository.save(milestone);
            refreshJobStatusAfterPayment(milestone);
        } else {
            milestone.setPaymentStatus(PaymentStatus.REJECTED);
            milestone.setVerifiedByAccountant(accountant);
            milestoneRepository.save(milestone);
        }

        return mapToResponse(milestone);
    }

    private void enforceMilestoneOwnership(OrderPaymentMilestone milestone, AppUser client) {
        UUID ownerId = (milestone.getBuildOrder() != null)
                ? milestone.getBuildOrder().getClient().getId()
                : milestone.getRepairRequest().getClient().getId();

        if (!ownerId.equals(client.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "You are not authorized to pay for this order");
        }
    }

    private void refreshJobStatusAfterPayment(OrderPaymentMilestone milestone) {
        if (milestone.getBuildOrder() != null) {
            BuildOrder order = milestone.getBuildOrder();
            BigDecimal totalPaid = milestoneRepository.sumPaidAmountByBuildOrderId(order.getId());
            if (order.getStatus() == OrderStatus.AWAITING_DEPOSIT && totalPaid.compareTo(BigDecimal.ZERO) > 0) {
                order.setStatus(OrderStatus.DEPOSIT_PAID);
                buildOrderRepository.save(order);
            } else if (order.getStatus() == OrderStatus.COMPLETED_AWAITING_BALANCE
                    && totalPaid.compareTo(order.getTotalQuotedAmount()) >= 0) {
                order.setStatus(OrderStatus.READY_FOR_RELEASE);
                buildOrderRepository.save(order);
            }
        } else if (milestone.getRepairRequest() != null) {
            RepairRequest repair = milestone.getRepairRequest();
            BigDecimal totalPaid = milestoneRepository.sumPaidAmountByRepairRequestId(repair.getId());
            if (repair.getStatus() == OrderStatus.AWAITING_DEPOSIT && totalPaid.compareTo(BigDecimal.ZERO) > 0) {
                repair.setStatus(OrderStatus.DEPOSIT_PAID);
                repairRequestRepository.save(repair);
            } else if (repair.getStatus() == OrderStatus.COMPLETED_AWAITING_BALANCE
                    && totalPaid.compareTo(repair.getQuotedAmount()) >= 0) {
                repair.setStatus(OrderStatus.READY_FOR_RELEASE);
                repairRequestRepository.save(repair);
            }
        }
    }
    public PaymentMilestoneResponse mapToResponse(OrderPaymentMilestone m) {
        String jobRef = (m.getBuildOrder() != null)
                ? m.getBuildOrder().getOrderNumber()
                : (m.getRepairRequest() != null ? m.getRepairRequest().getRepairNumber() : null);
        return new PaymentMilestoneResponse(
                m.getId(),
                m.getBuildOrder() != null ? m.getBuildOrder().getId() : null,
                m.getRepairRequest() != null ? m.getRepairRequest().getId() : null,
                jobRef,
                m.getMilestoneName(),
                m.getPercentage(),
                m.getAmountDue(),
                m.getAmountPaid(),
                m.getPaymentMethod() != null ? m.getPaymentMethod().name() : null,
                m.getPaymentStatus().name(),
                m.getTransactionReference(),
                m.getEftSlipUrl(),
                m.getPaidAt(),
                m.getCreatedAt()
        );
    }
}
