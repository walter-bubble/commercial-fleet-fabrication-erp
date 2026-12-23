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
import com.JomeTech.jometech.util.PayoutFailureClassifier;
import com.JomeTech.jometech.util.PayoutGuards;
import com.JomeTech.jometech.util.TextUtils;
import com.PaymentKit.config.core.PaymentEvent;
import com.PaymentKit.config.core.PaymentResponse;
import com.PaymentKit.config.core.PaymentRouter;
import com.PaymentKit.config.core.PayoutRequest;
import com.PaymentKit.config.persistence.PaymentProvider;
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
import java.util.UUID;
@Slf4j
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
    private final TransactionTemplate transactionTemplate;

    @Value("${app.payout.mark-failed-after-minutes:30}")
    private long markFailedAfterMinutes;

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
    @Auditable(action = "CREATE_PURCHASE_REQUISITION")
    public PurchaseRequisitionResponse createRequisitionByStores(CreatePurchaseRequisitionRequest request, AppUser storesOfficer) {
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
    @Auditable(action = "FORMULATE_PURCHASE_BUDGET")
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
    @Auditable(action = "SUPER_ADMIN_REVIEW_REQUISITION")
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

    @Auditable(action = "DISBURSE_PURCHASE_FUNDS")
    public PurchaseRequisitionResponse disburseRequisitionFunds(UUID requisitionId, PaymentMethod method, String manualRef, AppUser accountant) {
        record MpesaWork(String payoutRef, BigDecimal amount, String recipient, String reqNumber) {}

        // [CHANGED] Step 1 (Short Tx): Check PROCESSING first, validate approval, and commit PROCESSING + ref BEFORE calling M-Pesa
        MpesaWork mpesaWork = transactionTemplate.execute(status -> {
            PurchaseRequisition req = requisitionRepository.findByIdForUpdate(requisitionId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REQUISITION_NOT_FOUND", "Purchase requisition not found"));

            // [CHANGED] Moved PROCESSING guard ABOVE the APPROVED/FAILED guard so in-flight payouts return 409 Conflict instead of 403
            if (req.getStatus() == RequisitionStatus.PROCESSING) {
                throw new ApiException(HttpStatus.CONFLICT, "PAYOUT_IN_PROGRESS", "An M-Pesa payout is already in progress for this requisition");
            }

            if ((req.getStatus() != RequisitionStatus.APPROVED && req.getStatus() != RequisitionStatus.FAILED)
                    || req.getApprovedBySuperAdmin() == null) {
                throw new ApiException(HttpStatus.FORBIDDEN, "SUPER_ADMIN_APPROVAL_REQUIRED", "Unauthorized disbursement: Super Admin approval is mandatory before releasing funds");
            }

            req.setPaymentMethod(method);
            req.setDisbursedByAccountant(accountant);
            req.setDisbursedAt(Instant.now());

            if (method == PaymentMethod.MPESA) {
                int nextAttempt = (req.getAttemptCount() == null ? 0 : req.getAttemptCount()) + 1;
                String payoutRef = req.getRequisitionNumber() + "-A" + nextAttempt;

                req.setAttemptCount(nextAttempt);
                req.setDisbursementReference(payoutRef);
                appendAttemptedReference(req, payoutRef);
                req.setFailureReason(null);
                req.setStatus(RequisitionStatus.PROCESSING);
                requisitionRepository.save(req);

                return new MpesaWork(payoutRef, req.getTotalBudgetAmount(), req.getSupplierPhoneOrPaybill(), req.getRequisitionNumber());
            } else {
                if (manualRef == null || manualRef.isBlank()) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "REFERENCE_REQUIRED", "Paybill/EFT/Cash transaction reference is required");
                }
                req.setDisbursementReference(manualRef.trim());
                req.setStatus(RequisitionStatus.DISBURSED);
                requisitionRepository.save(req);
                return null;
            }
        });

        // [CHANGED] Step 2 (No Tx): Call PaymentRouter outside any transaction so webhook callbacks never race the commit
        if (mpesaWork != null) {
            PaymentResponse response;
            try {
                response = paymentRouter.payout(new PayoutRequest(
                        PaymentProvider.MPESA, mpesaWork.payoutRef(), mpesaWork.amount(),
                        "KES", mpesaWork.recipient(), "Procurement Payout: " + mpesaWork.reqNumber()));
            } catch (Exception ex) {
                boolean maybeSent = PayoutFailureClassifier.mayHaveBeenSent(ex);
                transactionTemplate.executeWithoutResult(status -> {
                    PurchaseRequisition req = requisitionRepository.findById(requisitionId).orElseThrow();
                    if (req.getStatus() == RequisitionStatus.PROCESSING) {
                        if (maybeSent) {
                            req.setFailureReason(TextUtils.truncate("UNCERTAIN - M-Pesa may have received this payout: " + ex.getMessage(), 500));
                        } else {
                            req.setStatus(RequisitionStatus.FAILED);
                            req.setFailureReason(TextUtils.truncate(ex.getMessage(), 500));
                        }
                        requisitionRepository.save(req);
                    }
                });
                if (maybeSent) {
                    throw new ApiException(HttpStatus.BAD_GATEWAY, "MPESA_PAYOUT_UNCERTAIN",
                            "M-Pesa did not confirm this payout and it may have gone through. Do NOT retry. Check the M-Pesa portal first.");
                }
                throw new ApiException(HttpStatus.BAD_GATEWAY, "MPESA_PAYOUT_FAILED",
                        "M-Pesa B2C initiation failed: " + TextUtils.truncate(ex.getMessage(), 200));
            }

            // Payout accepted: a failure below must NOT mark the requisition failed
            if (response != null && response.referenceId() != null && !response.referenceId().equals(mpesaWork.payoutRef())) {
                transactionTemplate.executeWithoutResult(status -> {
                    PurchaseRequisition req = requisitionRepository.findById(requisitionId).orElseThrow();
                    req.setDisbursementReference(response.referenceId());
                    appendAttemptedReference(req, response.referenceId());
                    requisitionRepository.save(req);
                });
            }
        }

        // [CHANGED] Reload fresh requisition to map DTO cleanly inside a read transaction
        return transactionTemplate.execute(status ->
                mapToResponse(requisitionRepository.findById(requisitionId).orElseThrow())
        );
    }

    @Transactional
    @Auditable(action = "MARK_REQUISITION_PAYOUT_FAILED")
    public PurchaseRequisitionResponse markRequisitionPayoutFailed(UUID requisitionId, MarkPayoutFailedRequest request) {
        PurchaseRequisition req = requisitionRepository.findByIdForUpdate(requisitionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REQUISITION_NOT_FOUND", "Purchase requisition not found"));

        if (req.getStatus() != RequisitionStatus.PROCESSING) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATE", "Only requisitions stuck in PROCESSING can be marked failed");
        }
        PayoutGuards.requireMinimumWait(req.getDisbursedAt(), markFailedAfterMinutes);

        req.setStatus(RequisitionStatus.FAILED);
        req.setFailureReason(TextUtils.truncate(
                "Marked failed (confirmed not paid in M-Pesa): " + request.reason(), 500));
        return mapToResponse(requisitionRepository.save(req));
    }
    @Transactional
    @Auditable(action = "CONFIRM_REQUISITION_PAYOUT_PAID")
    public PurchaseRequisitionResponse confirmRequisitionDisbursed(UUID requisitionId, ConfirmPayoutPaidRequest request) {
        PurchaseRequisition req = requisitionRepository.findByIdForUpdate(requisitionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REQUISITION_NOT_FOUND", "Purchase requisition not found"));

        if (req.getStatus() != RequisitionStatus.PROCESSING && req.getStatus() != RequisitionStatus.FAILED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATE",
                    "Only PROCESSING or FAILED requisitions can be confirmed as paid");
        }
        req.setStatus(RequisitionStatus.DISBURSED);
        req.setFailureReason(TextUtils.truncate(
                "Manually confirmed paid. M-Pesa receipt " + request.mpesaReceiptNumber().toUpperCase(), 500));
        return mapToResponse(requisitionRepository.save(req));
    }

    @EventListener
    @Transactional
    public void onRequisitionPayoutResult(PaymentEvent event) {
        String ref = event.referenceId();
        if (ref == null) return;
        if (event.status() != TransactionStatus.COMPLETED && event.status() != TransactionStatus.FAILED) return;

        requisitionRepository.findByAnyAttemptedReference(ref)
                .ifPresent(found -> applyRequisitionPayoutResult(found.getId(), event));
    }

    private void applyRequisitionPayoutResult(UUID requisitionId, PaymentEvent event) {
        PurchaseRequisition req = requisitionRepository.findByIdForUpdate(requisitionId).orElse(null);
        if (req == null) return;

        String ref = event.referenceId();
        boolean currentAttempt = ref.equals(req.getDisbursementReference());
        boolean alreadyPaid = req.getStatus() == RequisitionStatus.DISBURSED
                || req.getStatus() == RequisitionStatus.RECEIVED_IN_STOCK;

        if (event.status() == TransactionStatus.COMPLETED) {
            if (alreadyPaid) {
                if (!currentAttempt) {   // a different attempt also paid: money went out twice
                    log.error("DUPLICATE PAYOUT for requisition {}: {} completed but {} already paid it",
                            req.getRequisitionNumber(), ref, req.getDisbursementReference());
                    req.setFailureReason(TextUtils.truncate("DUPLICATE PAYOUT: " + ref + " also completed (receipt "
                            + event.providerReceiptNumber() + "). Reverse one payment in M-Pesa.", 500));
                    requisitionRepository.save(req);
                }
                return;
            }
            req.setStatus(RequisitionStatus.DISBURSED);
            req.setDisbursementReference(ref);   // keep the attempt that actually paid
            req.setFailureReason(currentAttempt ? null : TextUtils.truncate(
                    "Paid by earlier attempt " + ref + " (receipt " + event.providerReceiptNumber() + ")", 500));
            requisitionRepository.save(req);
        } else {
            if (!currentAttempt || alreadyPaid) return;   // stale failure: ignore
            req.setStatus(RequisitionStatus.FAILED);
            req.setFailureReason(TextUtils.truncate(event.failureReason(), 500));
            requisitionRepository.save(req);
        }
    }


        @Transactional
        @Auditable(action = "CREATE_INVENTORY_ITEM")
        public InventoryItemResponse createInventoryItem (CreateInventoryItemRequest request){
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
        public List<InventoryItemResponse> getAllInventoryItems () {
            return inventoryItemRepository.findAllByOrderByNameAsc()
                    .stream()
                    .map(this::mapInventoryToResponse)
                    .toList();
        }

        // [ADDED] Get single inventory item detail
        @Transactional(readOnly = true)
        public InventoryItemResponse getInventoryItemById (UUID itemId){
            InventoryItem item = inventoryItemRepository.findById(itemId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ITEM_NOT_FOUND", "Inventory item not found"));
            return mapInventoryToResponse(item);
        }

        // [ADDED] List low-stock items mapped to DTO
        @Transactional(readOnly = true)
        public List<InventoryItemResponse> getLowStockInventoryItems () {
            return inventoryItemRepository.findLowStockItems()
                    .stream()
                    .map(this::mapInventoryToResponse)
                    .toList();
        }

        // [ADDED] Paginated purchase requisitions with optional status filter
        @Transactional(readOnly = true)
        public Page<PurchaseRequisitionResponse> getRequisitions (RequisitionStatus status, Pageable pageable){
            Page<PurchaseRequisition> page = (status != null)
                    ? requisitionRepository.findByStatus(status, pageable)
                    : requisitionRepository.findAll(pageable);
            return page.map(this::mapToResponse);
        }

        // [ADDED] Single purchase requisition detail
        @Transactional(readOnly = true)
        public PurchaseRequisitionResponse getRequisitionById (UUID requisitionId){
            PurchaseRequisition req = requisitionRepository.findById(requisitionId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REQUISITION_NOT_FOUND", "Purchase requisition not found"));
            return mapToResponse(req);
        }

        // [ADDED] InventoryItem entity-to-DTO mapper
        public InventoryItemResponse mapInventoryToResponse (InventoryItem i){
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
        public PurchaseRequisitionResponse receiveStockIntoStore (UUID requisitionId){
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
            List<RequisitionItemResponse> itemResponses = r.getItems().stream() // [FIXED] Added <RequisitionItemResponse> generic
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
                    r.getDisbursedAt(),
                    r.getFailureReason()
            );
        }

    private void appendAttemptedReference(PurchaseRequisition req, String ref) {
        if (ref == null || ref.isBlank()) {
            return;
        }
        String existing = req.getAttemptedReferences();
        if (existing == null || existing.isBlank()) {
            req.setAttemptedReferences(TextUtils.truncate(ref, 500));
        } else if (!("," + existing + ",").contains("," + ref + ",")) {
            req.setAttemptedReferences(TextUtils.truncate(existing + "," + ref, 500));
        }
    }


    private String generateUniqueRequisitionNumber() {
            String datePart = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
            String candidate;
            do {
                candidate = "JOM-REQ-" + datePart + "-" + String.format("%04d", RANDOM.nextInt(10000)); // [FIXED] Generic prefix
            } while (requisitionRepository.existsByRequisitionNumber(candidate));
            return candidate;
        }
    }