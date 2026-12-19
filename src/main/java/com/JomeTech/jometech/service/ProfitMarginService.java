package com.JomeTech.jometech.service;

import com.JomeTech.jometech.dto.response.JobProfitMarginResponse;
import com.JomeTech.jometech.dto.response.WorkshopFinancialSummaryResponse;
import com.JomeTech.jometech.enums.PayrollStatus;
import com.JomeTech.jometech.enums.RequisitionStatus;
import com.JomeTech.jometech.model.BuildOrder;
import com.JomeTech.jometech.model.RepairRequest;
import com.JomeTech.jometech.repository.*;
import com.walter.toolkit.security_starter.audit.Auditable;
import com.walter.toolkit.security_starter.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProfitMarginService {

    private final BuildOrderRepository buildOrderRepository;
    private final RepairRequestRepository repairRequestRepository;
    private final OrderPaymentMilestoneRepository paymentMilestoneRepository;
    private final MaterialIssueRepository materialIssueRepository;
    private final DirectJobExpenseRepository directJobExpenseRepository;
    private final PurchaseRequisitionRepository requisitionRepository;
    private final PayrollBatchRepository payrollBatchRepository;
    private final InventoryItemRepository inventoryItemRepository;

    private static final BigDecimal LOW_MARGIN_THRESHOLD = BigDecimal.valueOf(20.00);

    @Transactional(readOnly = true)
    @Auditable(action = "VIEW_ORDER_PROFIT_MARGIN")
    public JobProfitMarginResponse calculateBuildOrderMargin(UUID buildOrderId) {
        BuildOrder order = buildOrderRepository.findById(buildOrderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Build order not found"));

        BigDecimal revenue = (order.getTotalQuotedAmount() != null) ? order.getTotalQuotedAmount() : BigDecimal.ZERO;
        BigDecimal collected = paymentMilestoneRepository.sumPaidAmountByBuildOrderId(buildOrderId);
        BigDecimal materialCost = materialIssueRepository.sumTotalMaterialCostByBuildOrderId(buildOrderId);
        BigDecimal directExpenses = directJobExpenseRepository.sumTotalExpensesByBuildOrderId(buildOrderId);

        BigDecimal totalCost = materialCost.add(directExpenses);
        BigDecimal grossProfit = revenue.subtract(totalCost);

        BigDecimal marginPercent = calculateMarginPercentage(revenue, grossProfit);

        String vehicleInfo = (order.getChassisModel() != null)
                ? order.getChassisModel().getModelName()
                : (order.getCustomVehicleModel() != null ? order.getCustomVehicleModel() : "Custom Vehicle");

        boolean lowMarginAlert = revenue.compareTo(BigDecimal.ZERO) > 0
                && marginPercent.compareTo(LOW_MARGIN_THRESHOLD) < 0;

        return new JobProfitMarginResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getOrderType().name(),
                order.getClient().getFullName(),
                vehicleInfo,
                revenue,
                collected,
                materialCost,
                directExpenses,
                totalCost,
                grossProfit,
                marginPercent,
                lowMarginAlert
        );
    }
    @Transactional(readOnly = true)
    @Auditable(action = "VIEW_REPAIR_PROFIT_MARGIN")
    public JobProfitMarginResponse calculateRepairMargin(UUID repairRequestId) {
        RepairRequest repair = repairRequestRepository.findById(repairRequestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REPAIR_NOT_FOUND", "Repair request not found"));

        BigDecimal revenue = (repair.getQuotedAmount() != null) ? repair.getQuotedAmount() : BigDecimal.ZERO;
        BigDecimal collected = paymentMilestoneRepository.sumPaidAmountByRepairRequestId(repairRequestId);
        BigDecimal materialCost = materialIssueRepository.sumTotalMaterialCostByRepairRequestId(repairRequestId);
        BigDecimal directExpenses = directJobExpenseRepository.sumTotalExpensesByRepairRequestId(repairRequestId);

        BigDecimal totalCost = materialCost.add(directExpenses);
        BigDecimal grossProfit = revenue.subtract(totalCost);
        BigDecimal marginPercent = calculateMarginPercentage(revenue, grossProfit);

        boolean lowMarginAlert = revenue.compareTo(BigDecimal.ZERO) > 0
                && marginPercent.compareTo(LOW_MARGIN_THRESHOLD) < 0;

        return new JobProfitMarginResponse(
                repair.getId(),
                repair.getRepairNumber(),
                "REPAIR",
                repair.getClient().getFullName(),
                repair.getVehicleModel(),
                revenue,
                collected,
                materialCost,
                directExpenses,
                totalCost,
                grossProfit,
                marginPercent,
                lowMarginAlert
        );
    }

    @Transactional(readOnly = true)
    @Auditable(action = "VIEW_WORKSHOP_FINANCIAL_SUMMARY")
    public WorkshopFinancialSummaryResponse getWorkshopFinancialSummary() {
        BigDecimal totalRevenue = buildOrderRepository.sumTotalActiveQuotedRevenue()
                .add(repairRequestRepository.sumTotalActiveRepairRevenue());
        BigDecimal totalMaterialsIssued = materialIssueRepository.sumAllMaterialCosts();
        BigDecimal totalDirectExpenses = directJobExpenseRepository.sumAllDirectJobExpenses();
        BigDecimal totalProcurementDisbursed = requisitionRepository.sumTotalDisbursedProcurement();
        BigDecimal totalPayrollDisbursed = payrollBatchRepository.sumTotalDisbursedPayroll();

        BigDecimal netCompanyProfit = totalRevenue
                .subtract(totalMaterialsIssued)
                .subtract(totalDirectExpenses)
                .subtract(totalPayrollDisbursed);

        long lowStockCount = inventoryItemRepository.findLowStockItems().size();
        long pendingApprovals = requisitionRepository.findByStatusOrderByCreatedAtDesc(RequisitionStatus.PENDING_SUPER_ADMIN_APPROVAL).size()
                + payrollBatchRepository.findByStatusOrderByCreatedAtDesc(PayrollStatus.PENDING_SUPER_ADMIN_APPROVAL).size();

        return new WorkshopFinancialSummaryResponse(
                totalRevenue,
                totalMaterialsIssued,
                totalDirectExpenses,
                totalProcurementDisbursed,
                totalPayrollDisbursed,
                netCompanyProfit,
                lowStockCount,
                pendingApprovals
        );
    }
    private BigDecimal calculateMarginPercentage(BigDecimal revenue, BigDecimal grossProfit) {
        if (revenue.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        return grossProfit
                .multiply(BigDecimal.valueOf(100))
                .divide(revenue, 2, RoundingMode.HALF_UP);
    }
}
