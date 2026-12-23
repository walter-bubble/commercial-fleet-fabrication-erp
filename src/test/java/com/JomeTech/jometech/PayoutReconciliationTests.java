package com.JomeTech.jometech;

import com.JomeTech.jometech.dto.request.ConfirmPayoutPaidRequest;
import com.JomeTech.jometech.dto.request.MarkPayoutFailedRequest;
import com.JomeTech.jometech.enums.PaymentMethod;
import com.JomeTech.jometech.enums.PaymentStatus;
import com.JomeTech.jometech.enums.PayrollStatus;
import com.JomeTech.jometech.enums.RequisitionStatus;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.model.Employee;
import com.JomeTech.jometech.model.PayrollBatch;
import com.JomeTech.jometech.model.PayrollItem;
import com.JomeTech.jometech.model.PurchaseRequisition;
import com.JomeTech.jometech.repository.AppUserRepository;
import com.JomeTech.jometech.repository.BuildOrderRepository;
import com.JomeTech.jometech.repository.EmployeeRepository;
import com.JomeTech.jometech.repository.InventoryItemRepository;
import com.JomeTech.jometech.repository.MaterialIssueRepository;
import com.JomeTech.jometech.repository.PayrollBatchRepository;
import com.JomeTech.jometech.repository.PayrollItemRepository;
import com.JomeTech.jometech.repository.PurchaseRequisitionRepository;
import com.JomeTech.jometech.repository.RepairRequestRepository;
import com.JomeTech.jometech.service.PayrollPayoutExecutor;
import com.JomeTech.jometech.service.PayrollService;
import com.JomeTech.jometech.service.ProcurementService;
import com.PaymentKit.config.core.PaymentEvent;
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
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.ResourceAccessException;

import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Covers the payout reconciliation rules: late callbacks, duplicate payouts, guarded
 * mark-failed, manual confirm-paid, and ambiguous (possibly sent) M-Pesa failures.
 */
@ExtendWith(MockitoExtension.class)
public class PayoutReconciliationTests {

    private static final String PAYROLL_BASE = "JOM-PAY-20261220-0001-abcd1234";
    private static final String REQ_NUMBER = "JOM-REQ-20261220-0001";

    @Mock private PayrollBatchRepository payrollBatchRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private PayrollItemRepository payrollItemRepository;
    @Mock private PayrollPayoutExecutor payoutExecutor;
    @Mock private PaymentRouter paymentRouter;

    @Mock private InventoryItemRepository inventoryItemRepository;
    @Mock private MaterialIssueRepository materialIssueRepository;
    @Mock private PurchaseRequisitionRepository requisitionRepository;
    @Mock private BuildOrderRepository buildOrderRepository;
    @Mock private RepairRequestRepository repairRequestRepository;
    @Mock private AppUserRepository appUserRepository;

    // ---------- helpers ----------

    private TransactionTemplate immediateTransactionTemplate() {
        return new TransactionTemplate() {
            @Override
            public <T> T execute(TransactionCallback<T> action) {
                return action.doInTransaction(mock(org.springframework.transaction.TransactionStatus.class));
            }
        };
    }

    private PayrollService payrollService() {
        return new PayrollService(payrollBatchRepository, employeeRepository, payrollItemRepository,
                paymentRouter, payoutExecutor, immediateTransactionTemplate());
    }

    private ProcurementService procurementService() {
        return new ProcurementService(inventoryItemRepository, materialIssueRepository, requisitionRepository,
                buildOrderRepository, repairRequestRepository, appUserRepository, paymentRouter,
                immediateTransactionTemplate());
    }

    private AppUser user(String name) {
        AppUser u = new AppUser();
        u.setId(UUID.randomUUID());
        u.setFullName(name);
        return u;
    }

    private PayrollBatch approvedBatch() {
        PayrollBatch batch = new PayrollBatch();
        batch.setId(UUID.randomUUID());
        batch.setBatchNumber("JOM-PAY-20261220-0001");
        batch.setPeriodLabel("December 2026");
        batch.setStatus(PayrollStatus.APPROVED);
        batch.setApprovedBySuperAdmin(user("Admin User"));
        return batch;
    }

    private PayrollItem processingItem(PayrollBatch batch, String ref) {
        Employee worker = new Employee();
        worker.setId(UUID.randomUUID());
        worker.setFullName("John Kamau");
        worker.setNationalId("12345678");
        worker.setPhoneNumber("254712345678");
        worker.setJobTitle("Welder");

        PayrollItem item = new PayrollItem();
        item.setId(UUID.randomUUID());
        item.setPayrollBatch(batch);
        item.setEmployee(worker);
        item.setNetPay(new BigDecimal("45000.00"));
        item.setPaymentStatus(PaymentStatus.PROCESSING);
        item.setMpesaTransactionRef(ref);
        batch.setItems(new ArrayList<>(List.of(item)));
        return item;
    }

    private PurchaseRequisition approvedRequisition() {
        PurchaseRequisition req = new PurchaseRequisition();
        req.setId(UUID.randomUUID());
        req.setRequisitionNumber(REQ_NUMBER);
        req.setStatus(RequisitionStatus.APPROVED);
        req.setApprovedBySuperAdmin(user("Admin User"));
        req.setTotalBudgetAmount(new BigDecimal("120000.00"));
        req.setSupplierPhoneOrPaybill("254712345678");
        return req;
    }

    private PaymentEvent completed(String ref) {
        return new PaymentEvent(ref, PaymentProvider.MPESA, TransactionType.PAYOUT, TransactionStatus.COMPLETED,
                new BigDecimal("45000.00"), "KES", "ACC", "QWE123RTY4", null);
    }

    private PaymentEvent failed(String ref) {
        return new PaymentEvent(ref, PaymentProvider.MPESA, TransactionType.PAYOUT, TransactionStatus.FAILED,
                new BigDecimal("45000.00"), "KES", "ACC", null, "Insufficient funds");
    }

    // ---------- payroll ----------

    @Test
    void payroll_lateCompletionOfEarlierAttempt_marksPaid_andSecondCompletionIsFlaggedAsDuplicate() {
        PayrollService service = payrollService();
        PayrollBatch batch = approvedBatch();
        PayrollItem item = processingItem(batch, PAYROLL_BASE + "-A2");   // the retry (-A2) is in flight

        when(payrollBatchRepository.findByIdForUpdate(batch.getId())).thenReturn(Optional.of(batch));
        when(payrollItemRepository.findFirstByMpesaTransactionRefStartingWith(PAYROLL_BASE + "-A"))
                .thenReturn(Optional.of(item));

        // the ORIGINAL attempt (-A1) completes late
        service.onB2CPayoutResult(completed(PAYROLL_BASE + "-A1"));

        assertEquals(PaymentStatus.PAID, item.getPaymentStatus());
        assertEquals(PAYROLL_BASE + "-A1", item.getMpesaTransactionRef());
        assertTrue(item.getFailureReason().startsWith("Paid by earlier attempt"));
        assertEquals(PayrollStatus.DISBURSED, batch.getStatus());

        // the retry (-A2) then ALSO completes: money went out twice
        service.onB2CPayoutResult(completed(PAYROLL_BASE + "-A2"));

        assertEquals(PAYROLL_BASE + "-A1", item.getMpesaTransactionRef());
        assertTrue(item.getFailureReason().startsWith("DUPLICATE PAYOUT"));
    }

    @Test
    void payroll_staleFailureOfEarlierAttempt_isIgnored() {
        PayrollService service = payrollService();
        PayrollBatch batch = approvedBatch();
        PayrollItem item = processingItem(batch, PAYROLL_BASE + "-A2");

        when(payrollItemRepository.findFirstByMpesaTransactionRefStartingWith(PAYROLL_BASE + "-A"))
                .thenReturn(Optional.of(item));

        service.onB2CPayoutResult(failed(PAYROLL_BASE + "-A1"));

        assertEquals(PaymentStatus.PROCESSING, item.getPaymentStatus());
        assertEquals(PAYROLL_BASE + "-A2", item.getMpesaTransactionRef());
    }

    @Test
    void payroll_markFailed_isRefusedTooEarly_thenAllowedAfterTheWaitingPeriod() {
        PayrollService service = payrollService();
        ReflectionTestUtils.setField(service, "markFailedAfterMinutes", 30L);
        PayrollBatch batch = approvedBatch();
        PayrollItem item = processingItem(batch, PAYROLL_BASE + "-A1");
        item.setProcessingStartedAt(Instant.now().minus(5, ChronoUnit.MINUTES));

        when(payrollItemRepository.findByIdForUpdate(item.getId())).thenReturn(Optional.of(item));
        MarkPayoutFailedRequest request =
                new MarkPayoutFailedRequest("Safaricom portal shows no record for this reference", true);

        ApiException tooEarly = assertThrows(ApiException.class,
                () -> service.markPayrollItemFailed(item.getId(), request));
        assertEquals(HttpStatus.CONFLICT, tooEarly.getStatus());
        assertEquals(PaymentStatus.PROCESSING, item.getPaymentStatus());

        item.setProcessingStartedAt(Instant.now().minus(31, ChronoUnit.MINUTES));
        service.markPayrollItemFailed(item.getId(), request);

        assertEquals(PaymentStatus.FAILED, item.getPaymentStatus());
        assertNull(item.getProcessingStartedAt());
        assertTrue(item.getFailureReason().contains("confirmed not paid"));
    }

    @Test
    void payroll_confirmPaid_marksItemPaid_andPromotesBatchToDisbursed() {
        PayrollService service = payrollService();
        PayrollBatch batch = approvedBatch();
        PayrollItem item = processingItem(batch, PAYROLL_BASE + "-A1");

        when(payrollItemRepository.findByIdForUpdate(item.getId())).thenReturn(Optional.of(item));
        when(payrollBatchRepository.findByIdForUpdate(batch.getId())).thenReturn(Optional.of(batch));

        service.confirmPayrollItemPaid(item.getId(), new ConfirmPayoutPaidRequest("qwe123rty4"));

        assertEquals(PaymentStatus.PAID, item.getPaymentStatus());
        assertTrue(item.getFailureReason().contains("QWE123RTY4"));
        assertEquals(PayrollStatus.DISBURSED, batch.getStatus());
    }

    // ---------- requisitions ----------

    @Test
    void requisition_ambiguousTimeout_leavesRequisitionProcessing_andReportsUncertain() {
        ProcurementService service = procurementService();
        PurchaseRequisition req = approvedRequisition();

        when(requisitionRepository.findByIdForUpdate(req.getId())).thenReturn(Optional.of(req));
        when(requisitionRepository.findById(req.getId())).thenReturn(Optional.of(req));
        when(paymentRouter.payout(any())).thenThrow(new IllegalStateException("Unable to reach M-Pesa gateway",
                new ResourceAccessException("I/O error", new SocketTimeoutException("Read timed out"))));

        AppUser accountant = user("Finance User");
        ApiException ex = assertThrows(ApiException.class,
                () -> service.disburseRequisitionFunds(req.getId(), PaymentMethod.MPESA, null, accountant));

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatus());
        assertEquals(RequisitionStatus.PROCESSING, req.getStatus());     // NOT failed: money may have moved
        assertTrue(req.getFailureReason().startsWith("UNCERTAIN"));
        assertTrue(req.getAttemptedReferences().contains(REQ_NUMBER + "-A1"));
    }

    @Test
    void requisition_definiteFailure_marksFailed_soItCanBeRetried() {
        ProcurementService service = procurementService();
        PurchaseRequisition req = approvedRequisition();

        when(requisitionRepository.findByIdForUpdate(req.getId())).thenReturn(Optional.of(req));
        when(requisitionRepository.findById(req.getId())).thenReturn(Optional.of(req));
        when(paymentRouter.payout(any())).thenThrow(new IllegalStateException("Security credential could not be generated"));

        AppUser accountant = user("Finance User");
        ApiException ex = assertThrows(ApiException.class,
                () -> service.disburseRequisitionFunds(req.getId(), PaymentMethod.MPESA, null, accountant));

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatus());
        assertEquals(RequisitionStatus.FAILED, req.getStatus());
    }

    @Test
    void requisition_secondCompletionForTheSameRequisition_isFlaggedAsDuplicatePayout() {
        ProcurementService service = procurementService();
        PurchaseRequisition req = approvedRequisition();
        req.setStatus(RequisitionStatus.DISBURSED);
        req.setDisbursementReference(REQ_NUMBER + "-A1");
        req.setAttemptedReferences(REQ_NUMBER + "-A1," + REQ_NUMBER + "-A2");

        when(requisitionRepository.findByAnyAttemptedReference(REQ_NUMBER + "-A2")).thenReturn(Optional.of(req));
        when(requisitionRepository.findByIdForUpdate(req.getId())).thenReturn(Optional.of(req));

        service.onRequisitionPayoutResult(completed(REQ_NUMBER + "-A2"));

        assertEquals(RequisitionStatus.DISBURSED, req.getStatus());
        assertEquals(REQ_NUMBER + "-A1", req.getDisbursementReference());
        assertTrue(req.getFailureReason().startsWith("DUPLICATE PAYOUT"));
    }

    @Test
    void requisition_staleFailureOfEarlierAttempt_isIgnored() {
        ProcurementService service = procurementService();
        PurchaseRequisition req = approvedRequisition();
        req.setStatus(RequisitionStatus.PROCESSING);
        req.setDisbursementReference(REQ_NUMBER + "-A2");
        req.setAttemptedReferences(REQ_NUMBER + "-A1," + REQ_NUMBER + "-A2");

        when(requisitionRepository.findByAnyAttemptedReference(REQ_NUMBER + "-A1")).thenReturn(Optional.of(req));
        when(requisitionRepository.findByIdForUpdate(req.getId())).thenReturn(Optional.of(req));

        service.onRequisitionPayoutResult(failed(REQ_NUMBER + "-A1"));

        assertEquals(RequisitionStatus.PROCESSING, req.getStatus());
    }

    @Test
    void requisition_markFailed_isRefusedTooEarly_thenAllowedAfterTheWaitingPeriod() {
        ProcurementService service = procurementService();
        ReflectionTestUtils.setField(service, "markFailedAfterMinutes", 30L);
        PurchaseRequisition req = approvedRequisition();
        req.setStatus(RequisitionStatus.PROCESSING);
        req.setDisbursedAt(Instant.now().minus(5, ChronoUnit.MINUTES));

        when(requisitionRepository.findByIdForUpdate(req.getId())).thenReturn(Optional.of(req));
        when(requisitionRepository.save(any(PurchaseRequisition.class))).thenAnswer(inv -> inv.getArgument(0));
        MarkPayoutFailedRequest request =
                new MarkPayoutFailedRequest("Safaricom portal shows no record for this reference", true);

        ApiException tooEarly = assertThrows(ApiException.class,
                () -> service.markRequisitionPayoutFailed(req.getId(), request));
        assertEquals(HttpStatus.CONFLICT, tooEarly.getStatus());
        assertEquals(RequisitionStatus.PROCESSING, req.getStatus());

        req.setDisbursedAt(Instant.now().minus(31, ChronoUnit.MINUTES));
        service.markRequisitionPayoutFailed(req.getId(), request);

        assertEquals(RequisitionStatus.FAILED, req.getStatus());
    }

    @Test
    void requisition_confirmPaid_movesToDisbursed_soStockCanBeReceived() {
        ProcurementService service = procurementService();
        PurchaseRequisition req = approvedRequisition();
        req.setStatus(RequisitionStatus.PROCESSING);

        when(requisitionRepository.findByIdForUpdate(req.getId())).thenReturn(Optional.of(req));
        when(requisitionRepository.save(any(PurchaseRequisition.class))).thenAnswer(inv -> inv.getArgument(0));

        service.confirmRequisitionDisbursed(req.getId(), new ConfirmPayoutPaidRequest("qwe123rty4"));

        assertEquals(RequisitionStatus.DISBURSED, req.getStatus());
        assertTrue(req.getFailureReason().contains("QWE123RTY4"));
    }
}
