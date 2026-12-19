package com.JomeTech.jometech.service;

import com.JomeTech.jometech.dto.request.AdminApprovalRequest;
import com.JomeTech.jometech.dto.request.CreatePayrollBatchRequest;
import com.JomeTech.jometech.dto.request.PayrollItemInput;
import com.JomeTech.jometech.enums.EmploymentType;
import com.JomeTech.jometech.enums.PaymentStatus;
import com.JomeTech.jometech.enums.PayrollStatus;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.model.Employee;
import com.JomeTech.jometech.model.PayrollBatch;
import com.JomeTech.jometech.model.PayrollItem;
import com.JomeTech.jometech.repository.EmployeeRepository;
import com.JomeTech.jometech.repository.PayrollBatchRepository;
import com.PaymentKit.config.core.PaymentRouter;
import com.PaymentKit.config.core.PayoutRequest;
import com.PaymentKit.config.persistence.PaymentProvider;
import com.walter.toolkit.security_starter.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PayrollService {

    private final PayrollBatchRepository payrollBatchRepository;
    private final EmployeeRepository employeeRepository;
    private final PaymentRouter paymentRouter;

    private static final SecureRandom RANDOM = new SecureRandom();

    @Transactional
    public PayrollBatch formulatePayrollBatch(CreatePayrollBatchRequest request, AppUser accountant) {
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

        return payrollBatchRepository.save(batch);
    }

    @Transactional
    public PayrollBatch reviewPayrollBySuperAdmin(UUID batchId, AdminApprovalRequest request, AppUser superAdmin) {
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

        return payrollBatchRepository.save(batch);
    }

    @Transactional
    public PayrollBatch disbursePayrollBatch(UUID batchId, AppUser accountant) {
        PayrollBatch batch = payrollBatchRepository.findById(batchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BATCH_NOT_FOUND", "Payroll batch not found"));

        if (batch.getStatus() != PayrollStatus.APPROVED || batch.getApprovedBySuperAdmin() == null) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "SUPER_ADMIN_APPROVAL_REQUIRED",
                    "Unauthorized payroll disbursement: Super Admin approval is mandatory"
            );
        }

        for (PayrollItem item : batch.getItems()) {
            if (item.getPaymentStatus() != PaymentStatus.PAID) {
                PayoutRequest payout = new PayoutRequest(
                        PaymentProvider.MPESA,
                        batch.getBatchNumber() + "-" + item.getEmployee().getNationalId(),
                        item.getNetPay(),
                        "KES",
                        item.getEmployee().getPhoneNumber(),
                        "Salary: " + batch.getPeriodLabel()
                );
                var response = paymentRouter.payout(payout);
                item.setMpesaTransactionRef(response.referenceId());
                item.setPaymentStatus(PaymentStatus.PAID);
            }
        }

        batch.setDisbursedByAccountant(accountant);
        batch.setDisbursedAt(Instant.now());
        batch.setStatus(PayrollStatus.DISBURSED);

        return payrollBatchRepository.save(batch);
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
