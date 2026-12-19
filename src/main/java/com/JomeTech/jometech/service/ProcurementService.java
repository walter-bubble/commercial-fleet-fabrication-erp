package com.JomeTech.jometech.service;

import com.JomeTech.jometech.dto.request.*;
import com.JomeTech.jometech.dto.response.InventoryItemResponse;
import com.JomeTech.jometech.dto.response.MaterialIssueResponse;
import com.JomeTech.jometech.dto.response.PurchaseRequisitionResponse;
import com.JomeTech.jometech.dto.response.RequisitionItemResponse;
import com.JomeTech.jometech.enums.PaymentMethod;
import com.JomeTech.jometech.enums.RequisitionStatus;
import com.JomeTech.jometech.model.*;
import com.JomeTech.jometech.repository.*;
import com.PaymentKit.config.core.PaymentRouter;
import com.PaymentKit.config.core.PayoutRequest;
import com.PaymentKit.config.persistence.PaymentProvider;
import com.walter.toolkit.security_starter.audit.Auditable;
import com.walter.toolkit.security_starter.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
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
    @Auditable(action = "ISSUE_MATERIAL_TO_JOB")
    public MaterialIssueResponse issueMaterialToJob(IssueMaterialRequest request, AppUser storesOfficer) {
        if (request.buildOrderId() == null && request.repairRequestId() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "JOB_REQUIRED", "Specify either build order or repair order");
        }
        InventoryItem item = inventoryItemRepository.findById(request.inventoryItemId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ITEM_NOT_FOUND", "Inventory item not found"));
        if (item.getQuantityInStock().compareTo(request.quantityIssued()) < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INSUFFICIENT_STOCK", "Not enough stock for " + item.getName());
        }
        AppUser foreman = appUserRepository.findById(request.requestedByForemanId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "FOREMAN_NOT_FOUND", "Requesting foreman is not found"));

        item.setQuantityInStock(item.getQuantityInStock().subtract(request.quantityIssued()));
        inventoryItemRepository.save(item);

        MaterialIssue issue = new MaterialIssue();
        if (request.buildOrderId() != null) {
            BuildOrder order = buildOrderRepository.findById(request.buildOrderId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Build order not found"));
            issue.setBuildOrder(order);
        }
        if (request.repairRequestId() != null) {
            RepairRequest repair = repairRequestRepository.findById(request.repairRequestId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REPAIR_NOT_FOUND", "Repair request not found"));
            issue.setRepairRequest(repair);
        }
        issue.setInventoryItem(item);
        issue.setQuantityIssued(request.quantityIssued());
        issue.setUnitCostAtIssue(item.getUnitCost());
        issue.setTotalCost(item.getUnitCost().multiply(request.quantityIssued()));
        issue.setRequestedByForeman(foreman);
        issue.setIssuedByStores(storesOfficer);

        MaterialIssue saved = materialIssueRepository.save(issue);
        String jobRef = (saved.getBuildOrder() != null) ? saved.getBuildOrder().getOrderNumber() : saved.getRepairRequest().getRepairNumber();

        return new MaterialIssueResponse(
                saved.getId(),
                saved.getBuildOrder() != null ? saved.getBuildOrder().getId() : null,
                saved.getRepairRequest() != null ? saved.getRepairRequest().getId() : null,
                jobRef,
                item.getName(),
                item.getUnitOfMeasure(),
                saved.getQuantityIssued(),
                saved.getUnitCostAtIssue(),
                saved.getTotalCost(),
                foreman.getFullName(),
                storesOfficer.getFullName(),
                saved.getIssuedAt()
        );
    }

    @Transactional
    public PurchaseRequisitionResponse createRequisitionByStores(CreatePurchaseRequisitionRequest request,AppUser storesOfficer){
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

        return mapToResponse(requisitionRepository.save(req));
    }

    @Transactional
    @Auditable(action = "CREATE_PURCHASE_REQUISITION")
    public PurchaseRequisitionResponse formulateBudgetByAccountant(UUID requisitionId, FormulatePurchaseBudgetRequest request, AppUser accountant) {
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

        return mapToResponse(requisitionRepository.save(req));
    }

    @Transactional
    @Auditable(action = "FORMULATE_PURCHASE_BUDGET")
    public PurchaseRequisitionResponse reviewRequisitionBySuperAdmin(UUID requisitionId, AdminApprovalRequest request, AppUser superAdmin) {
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

        return mapToResponse(requisitionRepository.save(req));
    }

    @Transactional
    @Auditable(action = "APPROVE_PURCHASE_REQUISITION")
    public PurchaseRequisitionResponse disburseRequisitionFunds(UUID requisitionId, PaymentMethod method, String manualRef, AppUser accountant) {
        PurchaseRequisition req = requisitionRepository.findById(requisitionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REQUISITION_NOT_FOUND", "Purchase requisition not found"));

        if (req.getStatus() != RequisitionStatus.APPROVED || req.getApprovedBySuperAdmin() == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "SUPER_ADMIN_APPROVAL_REQUIRED", "Unauthorized disbursement: Super Admin approval is mandatory before releasing funds");
        }

        if (method == PaymentMethod.MPESA) {
            String uniqueRef = req.getRequisitionNumber() + "-" + System.currentTimeMillis();
            PayoutRequest payout = new PayoutRequest(
                    PaymentProvider.MPESA,
                    uniqueRef,
                    req.getTotalBudgetAmount(),
                    "KES",
                    req.getSupplierPhoneOrPaybill(),
                    "Procurement Payout: " + req.getRequisitionNumber()
            );
            var response = paymentRouter.payout(payout);
            req.setDisbursementReference(response.referenceId());
        } else {
            if (manualRef == null || manualRef.isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "REFERENCE_REQUIRED", "Paybill/EFT/Cash transaction reference is required");
            }
            req.setDisbursementReference(manualRef.trim());
        }
        req.setPaymentMethod(method);
        req.setDisbursedByAccountant(accountant);
        req.setDisbursedAt(Instant.now());
        req.setStatus(RequisitionStatus.DISBURSED);
        return mapToResponse(requisitionRepository.save(req));
    }

    @Transactional
    @Auditable(action = "CREATE_INVENTORY_ITEM")
    public InventoryItemResponse createInventoryItem(CreateInventoryItemRequest request) {
        if (inventoryItemRepository.existsByItemCodeIgnoreCase(request.itemCode().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "ITEM_CODE_EXISTS", "Inventory item code already exists");
        }
        if (inventoryItemRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "ITEM_NAME_EXISTS", "Inventory item name already exists");
        }

        InventoryItem item = new InventoryItem();
        item.setItemCode(request.itemCode().trim().toUpperCase());
        item.setName(request.name().trim());
        item.setCategory(request.category().trim());
        item.setUnitOfMeasure(request.unitOfMeasure().trim());
        item.setQuantityInStock(request.initialQuantity());
        item.setReorderLevel(request.reorderLevel());
        item.setUnitCost(request.unitCost());

        return mapInventoryToResponse(inventoryItemRepository.save(item));
    }

    // [ADDED] List all store items (accessible to Foreman, Stores, Accountant, Super Admin)
    @Transactional(readOnly = true)
    public List<InventoryItemResponse> getAllInventoryItems() {
        return inventoryItemRepository.findAllByOrderByNameAsc()
                .stream()
                .map(this::mapInventoryToResponse)
                .toList();
    }

    // [ADDED] Get single inventory item detail
    @Transactional(readOnly = true)
    public InventoryItemResponse getInventoryItemById(UUID itemId) {
        InventoryItem item = inventoryItemRepository.findById(itemId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ITEM_NOT_FOUND", "Inventory item not found"));
        return mapInventoryToResponse(item);
    }

    // [ADDED] List low-stock items mapped to DTO
    @Transactional(readOnly = true)
    public List<InventoryItemResponse> getLowStockInventoryItems() {
        return inventoryItemRepository.findLowStockItems()
                .stream()
                .map(this::mapInventoryToResponse)
                .toList();
    }

    // [ADDED] Paginated purchase requisitions with optional status filter
    @Transactional(readOnly = true)
    public Page<PurchaseRequisitionResponse> getRequisitions(RequisitionStatus status, Pageable pageable) {
        Page<PurchaseRequisition> page = (status != null)
                ? requisitionRepository.findByStatus(status, pageable)
                : requisitionRepository.findAll(pageable);
        return page.map(this::mapToResponse);
    }

    // [ADDED] Single purchase requisition detail
    @Transactional(readOnly = true)
    public PurchaseRequisitionResponse getRequisitionById(UUID requisitionId) {
        PurchaseRequisition req = requisitionRepository.findById(requisitionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REQUISITION_NOT_FOUND", "Purchase requisition not found"));
        return mapToResponse(req);
    }

    // [ADDED] InventoryItem entity-to-DTO mapper
    public InventoryItemResponse mapInventoryToResponse(InventoryItem i) {
        boolean isLowStock = i.getQuantityInStock().compareTo(i.getReorderLevel()) <= 0;
        return new InventoryItemResponse(
                i.getId(),
                i.getItemCode(),
                i.getName(),
                i.getCategory(),
                i.getUnitOfMeasure(),
                i.getQuantityInStock(),
                i.getReorderLevel(),
                i.getUnitCost(),
                isLowStock,
                i.getUpdatedAt()
        );
    }

    @Transactional
    @Auditable(action = "RECEIVE_STOCK")
    public PurchaseRequisitionResponse receiveStockIntoStore(UUID requisitionId) {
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
        return mapToResponse(requisitionRepository.save(req));
    }

    public PurchaseRequisitionResponse mapToResponse(PurchaseRequisition r) {
        List itemResponses = r.getItems().stream()
                .map(i -> new RequisitionItemResponse(
                        i.getId(),
                        i.getInventoryItem().getId(),
                        i.getInventoryItem().getName(),
                        i.getInventoryItem().getUnitOfMeasure(),
                        i.getRequestedQuantity(),
                        i.getQuotedUnitPrice(),
                        i.getLineTotal()
                ))
                .toList();
        return new PurchaseRequisitionResponse(
                r.getId(),
                r.getRequisitionNumber(),
                r.getSupplierName(),
                r.getSupplierPhoneOrPaybill(),
                r.getTotalBudgetAmount(),
                r.getStatus().name(),
                r.getPaymentMethod() != null ? r.getPaymentMethod().name() : null,
                r.getDisbursementReference(),
                r.getRejectionReason(),
                r.getRequestedByStores() != null ? r.getRequestedByStores().getFullName() : null,
                r.getBudgetedByAccountant() != null ? r.getBudgetedByAccountant().getFullName() : null,
                r.getApprovedBySuperAdmin() != null ? r.getApprovedBySuperAdmin().getFullName() : null,
                itemResponses,
                r.getCreatedAt(),
                r.getApprovedAt(),
                r.getDisbursedAt()
        );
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

