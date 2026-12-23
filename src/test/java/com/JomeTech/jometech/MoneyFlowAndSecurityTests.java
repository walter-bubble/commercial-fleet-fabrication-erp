package com.JomeTech.jometech;

import com.JomeTech.jometech.enums.OrderStatus;
import com.JomeTech.jometech.enums.PaymentStatus;
import com.JomeTech.jometech.enums.PayrollStatus;
import com.JomeTech.jometech.enums.Role;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.model.BuildOrder;
import com.JomeTech.jometech.model.Employee;
import com.JomeTech.jometech.model.OrderPaymentMilestone;
import com.JomeTech.jometech.model.PayrollBatch;
import com.JomeTech.jometech.model.PayrollItem;
import com.JomeTech.jometech.repository.AddonOptionRepository;
import com.JomeTech.jometech.repository.BodyTypeRepository;
import com.JomeTech.jometech.repository.BuildMilestoneRepository;
import com.JomeTech.jometech.repository.BuildOrderRepository;
import com.JomeTech.jometech.repository.ChassisModelRepository;
import com.JomeTech.jometech.repository.EmployeeRepository;
import com.JomeTech.jometech.repository.OrderPaymentMilestoneRepository;
import com.JomeTech.jometech.repository.PayrollBatchRepository;
import com.JomeTech.jometech.repository.PayrollItemRepository;
import com.JomeTech.jometech.repository.ReadyMadeBodyRepository;
import com.JomeTech.jometech.repository.RepairRequestRepository;
import com.JomeTech.jometech.service.BuildOrderService;
import com.JomeTech.jometech.service.CloudinaryStorageService;
import com.JomeTech.jometech.service.PaymentProcessingService;
import com.JomeTech.jometech.service.PayrollPayoutExecutor;
import com.JomeTech.jometech.service.PayrollService;
import com.PaymentKit.config.core.PaymentEvent;
import com.PaymentKit.config.core.PaymentResponse;
import com.PaymentKit.config.core.PaymentRouter;
import com.PaymentKit.config.persistence.PaymentProvider;
import com.PaymentKit.config.persistence.TransactionStatus;
import com.PaymentKit.config.persistence.TransactionType;
import com.walter.toolkit.security_starter.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class MoneyFlowAndSecurityTests {

    @Mock private OrderPaymentMilestoneRepository milestoneRepository;
    @Mock private BuildOrderRepository buildOrderRepository;
    @Mock private RepairRequestRepository repairRequestRepository;
    @Mock private PaymentRouter paymentRouter;
    @Mock private CloudinaryStorageService cloudinaryStorageService;

    @Mock private PayrollBatchRepository payrollBatchRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private PayrollItemRepository payrollItemRepository;

    @Mock private BodyTypeRepository bodyTypeRepository;
    @Mock private ChassisModelRepository chassisModelRepository;
    @Mock private ReadyMadeBodyRepository readyMadeBodyRepository;
    @Mock private AddonOptionRepository addonOptionRepository;
    @Mock private BuildMilestoneRepository buildMilestoneRepository;

    private TransactionTemplate immediateTransactionTemplate() {
        return new TransactionTemplate() {
            @Override
            public <T> T execute(TransactionCallback<T> action) {
                return action.doInTransaction(mock(org.springframework.transaction.TransactionStatus.class));
            }
        };
    }

    @Test
    void paymentCallback_reconcilesExactAmount_updatesOrderStatus_andIgnoresDuplicateCallbacks() {
        PaymentProcessingService service = new PaymentProcessingService(
                milestoneRepository, buildOrderRepository, repairRequestRepository, paymentRouter, cloudinaryStorageService
        );

        BuildOrder order = new BuildOrder();
        order.setId(UUID.randomUUID());
        order.setOrderNumber("JOM-ORD-20261220-0001");
        order.setStatus(OrderStatus.AWAITING_DEPOSIT);
        order.setTotalQuotedAmount(new BigDecimal("500000.00"));

        OrderPaymentMilestone milestone = new OrderPaymentMilestone();
        milestone.setId(UUID.randomUUID());
        milestone.setBuildOrder(order);
        milestone.setMilestoneName("Initial 50% Deposit");
        milestone.setAmountDue(new BigDecimal("250000.00"));
        milestone.setAmountPaid(BigDecimal.ZERO);
        milestone.setPaymentStatus(PaymentStatus.PROCESSING);
        milestone.setTransactionReference("MPE-REF-123");

        when(milestoneRepository.findByTransactionReference("MPE-REF-123")).thenReturn(Optional.of(milestone));
        when(milestoneRepository.sumPaidAmountByBuildOrderId(order.getId())).thenReturn(new BigDecimal("250000.00"));

        PaymentEvent completedEvent = new PaymentEvent(
                "MPE-REF-123",
                PaymentProvider.MPESA,
                TransactionType.STK_PUSH,
                TransactionStatus.COMPLETED,
                new BigDecimal("250000.00"),
                "KES",
                "JOM-ORD-20261220-0001",
                "QWE123RTY4",
                null
        );

        service.onPaymentEvent(completedEvent);

        assertEquals(PaymentStatus.PAID, milestone.getPaymentStatus());
        assertEquals(new BigDecimal("250000.00"), milestone.getAmountPaid());
        assertEquals(OrderStatus.DEPOSIT_PAID, order.getStatus());

        // Duplicate callback must be ignored without double-crediting
        service.onPaymentEvent(completedEvent);
        assertEquals(new BigDecimal("250000.00"), milestone.getAmountPaid());
        verify(buildOrderRepository, times(1)).save(order);
    }

    @Test
    void payrollDisbursementAndCallback_marksItemsPaid_andPromotesBatchToDisbursed() {
        TransactionTemplate txTemplate = immediateTransactionTemplate();
        PayrollPayoutExecutor executor = new PayrollPayoutExecutor(payrollItemRepository, paymentRouter, txTemplate);
        PayrollService payrollService = new PayrollService(
                payrollBatchRepository, employeeRepository, payrollItemRepository, paymentRouter, executor, txTemplate
        );

        AppUser superAdmin = new AppUser();
        superAdmin.setId(UUID.randomUUID());
        superAdmin.setFullName("Admin User");

        AppUser accountant = new AppUser();
        accountant.setId(UUID.randomUUID());
        accountant.setFullName("Finance User");

        Employee worker = new Employee();
        worker.setId(UUID.randomUUID());
        worker.setFullName("John Kamau");
        worker.setNationalId("12345678");
        worker.setPhoneNumber("254712345678");
        worker.setJobTitle("Welder");

        PayrollBatch batch = new PayrollBatch();
        batch.setId(UUID.randomUUID());
        batch.setBatchNumber("JOM-PAY-20261220-0001");
        batch.setPeriodLabel("December 2026");
        batch.setStatus(PayrollStatus.APPROVED);
        batch.setApprovedBySuperAdmin(superAdmin);

        PayrollItem item = new PayrollItem();
        item.setId(UUID.randomUUID());
        item.setPayrollBatch(batch);
        item.setEmployee(worker);
        item.setNetPay(new BigDecimal("45000.00"));
        item.setPaymentStatus(PaymentStatus.PENDING);
        batch.setItems(List.of(item));

        String expectedAttemptRef = batch.getBatchNumber() + "-" + item.getId().toString().substring(0, 8) + "-A1";

        PaymentResponse mockPayoutResponse = PaymentResponse.builder()
                .referenceId(expectedAttemptRef)
                .provider(PaymentProvider.MPESA)
                .status(TransactionStatus.PENDING)
                .amount(new BigDecimal("45000.00"))
                .currency("KES")
                .message("Accepted")
                .build();

        when(payrollBatchRepository.findById(batch.getId())).thenReturn(Optional.of(batch));
        when(payrollBatchRepository.findByIdForUpdate(batch.getId())).thenReturn(Optional.of(batch));
        when(payrollBatchRepository.save(any(PayrollBatch.class))).thenAnswer(inv -> inv.getArgument(0));
        when(payrollItemRepository.findByIdForUpdate(item.getId())).thenReturn(Optional.of(item));
        when(paymentRouter.payout(any())).thenReturn(mockPayoutResponse);

        payrollService.disbursePayrollBatch(batch.getId(), accountant);

        assertEquals(PaymentStatus.PROCESSING, item.getPaymentStatus());
        assertEquals(expectedAttemptRef, item.getMpesaTransactionRef());
        assertEquals(PayrollStatus.APPROVED, batch.getStatus());

        // Simulate Daraja B2C webhook confirmation
        when(payrollItemRepository.findByMpesaTransactionRef(expectedAttemptRef)).thenReturn(Optional.of(item));
        PaymentEvent b2cCompleted = new PaymentEvent(
                expectedAttemptRef,
                PaymentProvider.MPESA,
                TransactionType.PAYOUT,
                TransactionStatus.COMPLETED,
                new BigDecimal("45000.00"),
                "KES",
                batch.getBatchNumber(),
                "ZXC987VBN6",
                null
        );

        payrollService.onB2CPayoutResult(b2cCompleted);

        assertEquals(PaymentStatus.PAID, item.getPaymentStatus());
        assertEquals(PayrollStatus.DISBURSED, batch.getStatus());
    }

    @Test
    void cancelOrder_blocksUnauthorizedClient_andRejectsInProgressOrder() {
        PaymentProcessingService paymentService = new PaymentProcessingService(
                milestoneRepository, buildOrderRepository, repairRequestRepository, paymentRouter, cloudinaryStorageService
        );
        BuildOrderService orderService = new BuildOrderService(
                buildOrderRepository, bodyTypeRepository, chassisModelRepository, readyMadeBodyRepository,
                addonOptionRepository, milestoneRepository, buildMilestoneRepository, cloudinaryStorageService, paymentService
        );

        AppUser ownerClient = new AppUser();
        ownerClient.setId(UUID.randomUUID());
        ownerClient.setRole(Role.CLIENT);

        AppUser otherClient = new AppUser();
        otherClient.setId(UUID.randomUUID());
        otherClient.setRole(Role.CLIENT);
        BuildOrder order = new BuildOrder();
        order.setId(UUID.randomUUID());
        order.setClient(ownerClient);
        order.setStatus(OrderStatus.AWAITING_DEPOSIT);
        when(buildOrderRepository.findById(order.getId())).thenReturn(Optional.of(order));
// 1. IDOR check: Client B cannot cancel Client A's order
        ApiException forbiddenEx = assertThrows(ApiException.class, () -> orderService.cancelOrder(order.getId(), otherClient));
        assertEquals(HttpStatus.FORBIDDEN, forbiddenEx.getStatus());
// 2. State guard: Owner cannot cancel once fabrication has started
        order.setStatus(OrderStatus.IN_PROGRESS);
        ApiException badStateEx = assertThrows(ApiException.class, () -> orderService.cancelOrder(order.getId(), ownerClient));
        assertEquals(HttpStatus.BAD_REQUEST, badStateEx.getStatus());
    }
}