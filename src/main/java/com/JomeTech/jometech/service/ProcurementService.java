package com.JomeTech.jometech.service;

import com.JomeTech.jometech.dto.request.*;
import com.JomeTech.jometech.enums.PaymentMethod;
import com.JomeTech.jometech.enums.RequisitionStatus;
import com.JomeTech.jometech.model.*;
import com.JomeTech.jometech.repository.*;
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
public class ProcurementService {

    private final InventoryItemRepository inventoryItemRepository;
    private final MaterialIssueRepository materialIssueRepository;
    private final PurchaseRequisitionRepository requisitionRepository;
    private final BuildOrderRepository buildOrderRepository;
    private final RepairRequestRepository repairRequestRepository;
    private final AppUserRepository appUserRepository;
    private final PaymentRouter paymentRouter;

    private static final SecureRandom RANDOM = new SecureRandom();

    @Transactional
    public MaterialIssue issueMaterialToJob(IssueMaterialRequest request, AppUser storesOfficer){
        if(request.buildOrderId() == null && request.repairRequestId() == null){
            throw new ApiException(HttpStatus.BAD_REQUEST,"JOB_REQUIRED","Specify either build order or repair order");
        }
        InventoryItem item = inventoryItemRepository.findById(request.inventoryItemId())
                .orElseThrow(()-> new ApiException(HttpStatus.NOT_FOUND,"ITEM_NOT_FOUND","Inventory item not found"));
        if(item.getQuantityInStock().compareTo(request.quantityIssued())<0){
            throw new ApiException(HttpStatus.BAD_REQUEST,"INSUFFICIENT_STOCK","Not enough stock for " + item.getName());
        }
        AppUser foreman = appUserRepository.findById(request.requestedByForemanId())
                .orElseThrow(()-> new ApiException(HttpStatus.NOT_FOUND,"FOREMAN_NOT_FOUND","Requesting foreman is not found"));

        item.setQuantityInStock(item.getQuantityInStock().subtract(request.quantityIssued()));
        inventoryItemRepository.save(item);

        MaterialIssue issue = new MaterialIssue();
        if(request.buildOrderId()!=null){
            BuildOrder order = buildOrderRepository.findById(request.buildOrderId())
                    .orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"ORDER_NOT_FOUND","Build order not found"));
            issue.setBuildOrder(order);
        }
        if(request.repairRequestId()!=null){
            RepairRequest repair = repairRequestRepository.findById(request.repairRequestId())
                    .orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"REPAIR_NOT_FOUND","Repair request not found"));
            issue.setRepairRequest(repair);
        }
        issue.setInventoryItem(item);
        issue.setQuantityIssued(request.quantityIssued());
        issue.setUnitCostAtIssue(item.getUnitCost());
        issue.setTotalCost(item.getUnitCost().multiply(request.quantityIssued()));
        issue.setRequestedByForeman(foreman);
        issue.setIssuedByStores(storesOfficer);

        return materialIssueRepository.save(issue);
    }

    @Transactional
    public PurchaseRequisition createRequisitionByStores(CreatePurchaseRequisitionRequest request,AppUser storesOfficer){
        PurchaseRequisition req = new PurchaseRequisition();
        req.setRequisitionNumber(generateUniqueRequisitionNumber());
        req.setSupplierName(request.suggestedSupplierName());
        req.setStatus(RequisitionStatus.SUBMITTED_TO_FINANCE);
        req.setRequestedByStores(storesOfficer);

        for (RequisitionItemRequest itemReq : request.items()) {
            InventoryItem item = inventoryItemRepository.findById(itemReq.inventoryItemId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ITEM_NOT_FOUND", "Inventory item not found"));

            RequisitionItem line = new RequisitionItem();
            line.setPurchaseRequisition(req);
            line.setInventoryItem(item);
            line.setRequestedQuantity(itemReq.requestedQuantity());
            req.getItems().add(line);
        }

        return requisitionRepository.save(req);
    }

    @Transactional
    public PurchaseRequisition formulateBudgetByAccountant(UUID requisitionId, FormulatePurchaseBudgetRequest request, AppUser accountant) {
        PurchaseRequisition req = requisitionRepository.findById(requisitionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REQUISITION_NOT_FOUND", "Purchase requisition not found"));

        if (req.getStatus() != RequisitionStatus.SUBMITTED_TO_FINANCE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATE", "Only requisitions submitted to finance can be budgeted");
        }

        BigDecimal totalBudget = BigDecimal.ZERO;
        for (BudgetItemPriceRequest priceReq : request.itemPrices()) {
            RequisitionItem line = req.getItems().stream()
                    .filter(i -> i.getId().equals(priceReq.requisitionItemId()))
                    .findFirst()
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "LINE_ITEM_NOT_FOUND", "Requisition item not found"));

            line.setQuotedUnitPrice(priceReq.quotedUnitPrice());
            BigDecimal lineTotal = priceReq.quotedUnitPrice().multiply(line.getRequestedQuantity());
            line.setLineTotal(lineTotal);
            totalBudget = totalBudget.add(lineTotal);
        }

        req.setSupplierName(request.supplierName().trim());
        req.setSupplierPhoneOrPaybill(request.supplierPhoneOrPaybill().trim());
        req.setTotalBudgetAmount(totalBudget);
        req.setBudgetedByAccountant(accountant);
        req.setStatus(RequisitionStatus.PENDING_SUPER_ADMIN_APPROVAL);

        return requisitionRepository.save(req);
    }

    @Transactional
    public PurchaseRequisition reviewRequisitionBySuperAdmin(UUID requisitionId, AdminApprovalRequest request, AppUser superAdmin) {
        PurchaseRequisition req = requisitionRepository.findById(requisitionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REQUISITION_NOT_FOUND", "Purchase requisition not found"));

        if (req.getStatus() != RequisitionStatus.PENDING_SUPER_ADMIN_APPROVAL) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATE", "Requisition is not pending Super Admin approval");
        }

        if (Boolean.TRUE.equals(request.approved())) {
            req.setStatus(RequisitionStatus.APPROVED);
            req.setApprovedBySuperAdmin(superAdmin);
            req.setApprovedAt(Instant.now());
        } else {
            req.setStatus(RequisitionStatus.REJECTED);
            req.setRejectionReason(request.rejectionReason());
        }

        return requisitionRepository.save(req);
    }

    @Transactional
    public PurchaseRequisition disburseRequisitionFunds(UUID requisitionId, PaymentMethod method, String manualRef, AppUser accountant) {
        PurchaseRequisition req = requisitionRepository.findById(requisitionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REQUISITION_NOT_FOUND", "Purchase requisition not found"));

        // STRICT HARD-BLOCK: Never allow disbursement without Super Admin approval
        if (req.getStatus() != RequisitionStatus.APPROVED || req.getApprovedBySuperAdmin() == null) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "SUPER_ADMIN_APPROVAL_REQUIRED",
                    "Unauthorized disbursement: Super Admin approval is mandatory before releasing funds"
            );
        }

        if (method == PaymentMethod.MPESA) {
            PayoutRequest payout = new PayoutRequest(
                    PaymentProvider.MPESA,
                    req.getRequisitionNumber(),
                    req.getTotalBudgetAmount(),
                    "KES",
                    req.getSupplierPhoneOrPaybill(),
                    "JOME-TECH Procurement Payout: " + req.getRequisitionNumber()
            );
            var response = paymentRouter.payout(payout);
            req.setDisbursementReference(response.referenceId());
        } else {
            if (manualRef == null || manualRef.isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "REFERENCE_REQUIRED", "Payment reference is required for non-M-Pesa disbursements");
            }
            req.setDisbursementReference(manualRef.trim());
        }

        req.setPaymentMethod(method);
        req.setDisbursedByAccountant(accountant);
        req.setDisbursedAt(Instant.now());
        req.setStatus(RequisitionStatus.DISBURSED);

        return requisitionRepository.save(req);
    }

    @Transactional
    public PurchaseRequisition receiveStockIntoStore(UUID requisitionId) {
        PurchaseRequisition req = requisitionRepository.findById(requisitionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REQUISITION_NOT_FOUND", "Purchase requisition not found"));

        if (req.getStatus() != RequisitionStatus.DISBURSED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "NOT_DISBURSED", "Funds must be disbursed before receiving stock");
        }

        for (RequisitionItem line : req.getItems()) {
            InventoryItem item = line.getInventoryItem();
            item.setQuantityInStock(item.getQuantityInStock().add(line.getRequestedQuantity()));
            item.setUnitCost(line.getQuotedUnitPrice());
            inventoryItemRepository.save(item);
        }
        req.setStatus(RequisitionStatus.RECEIVED_IN_STOCK);
        req.setReceivedInStockAt(Instant.now());
        return requisitionRepository.save(req);
    }
    private String generateUniqueRequisitionNumber() {
        String datePart = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String candidate;
        do {
            candidate = "JOM-REQ-" + datePart + "-" + String.format("%04d", RANDOM.nextInt(10000));
        } while (requisitionRepository.existsByRequisitionNumber(candidate));
        return candidate;
    }
}

