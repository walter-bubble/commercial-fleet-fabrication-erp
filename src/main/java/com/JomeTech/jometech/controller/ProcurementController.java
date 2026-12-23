package com.JomeTech.jometech.controller;

import com.JomeTech.jometech.dto.request.*;
import com.JomeTech.jometech.dto.response.InventoryItemResponse;
import com.JomeTech.jometech.dto.response.MaterialIssueResponse;
import com.JomeTech.jometech.dto.response.PurchaseRequisitionResponse;
import com.JomeTech.jometech.enums.PaymentMethod;
import com.JomeTech.jometech.enums.RequisitionStatus;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.model.InventoryItem;
import com.JomeTech.jometech.model.MaterialIssue;
import com.JomeTech.jometech.model.PurchaseRequisition;
import com.JomeTech.jometech.repository.InventoryItemRepository;
import com.JomeTech.jometech.service.ProcurementService;
import com.JomeTech.jometech.util.CurrentUserProvider;
import com.walter.toolkit.security_starter.response.ApiResponse;
import com.walter.toolkit.security_starter.user.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/procurement")
@RequiredArgsConstructor
public class ProcurementController {

    private final ProcurementService procurementService;
    private final CurrentUserProvider currentUserProvider;

    @PostMapping("/inventory")
    @PreAuthorize("hasAnyRole('PROCUREMENT_STORES', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<InventoryItemResponse>> createInventoryItem(
            @Valid @RequestBody CreateInventoryItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Inventory item created", procurementService.createInventoryItem(request)));
    }

    @GetMapping("/inventory")
    @PreAuthorize("hasAnyRole('WORKSHOP_FOREMAN', 'PROCUREMENT_STORES', 'ACCOUNTANT', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<InventoryItemResponse>>> getAllInventoryItems() {
        return ResponseEntity.ok(ApiResponse.success("Inventory items retrieved", procurementService.getAllInventoryItems()));
    }

    @GetMapping("/inventory/{itemId}")
    @PreAuthorize("hasAnyRole('WORKSHOP_FOREMAN', 'PROCUREMENT_STORES', 'ACCOUNTANT', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<InventoryItemResponse>> getInventoryItemById(@PathVariable UUID itemId) {
        return ResponseEntity.ok(ApiResponse.success("Inventory item details retrieved", procurementService.getInventoryItemById(itemId)));
    }

    @GetMapping("/inventory/low-stock")
    @PreAuthorize("hasAnyRole('PROCUREMENT_STORES', 'ACCOUNTANT', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<InventoryItemResponse>>> getLowStockItems() {
        return ResponseEntity.ok(ApiResponse.success("Low stock items retrieved", procurementService.getLowStockInventoryItems()));
    }

    @PostMapping("/inventory/issue")
    @PreAuthorize("hasRole('PROCUREMENT_STORES')")
    public ResponseEntity<ApiResponse<MaterialIssueResponse>> issueMaterial(
            @Valid @RequestBody IssueMaterialRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser stores = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Material issued to job", procurementService.issueMaterialToJob(request, stores)));
    }

    @PostMapping("/requisitions")
    @PreAuthorize("hasRole('PROCUREMENT_STORES')")
    public ResponseEntity<ApiResponse<PurchaseRequisitionResponse>> createRequisition(
            @Valid @RequestBody CreatePurchaseRequisitionRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser stores = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Purchase requisition submitted to Finance", procurementService.createRequisitionByStores(request, stores)));
    }

    @GetMapping("/requisitions")
    @PreAuthorize("hasAnyRole('PROCUREMENT_STORES', 'ACCOUNTANT', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Page<PurchaseRequisitionResponse>>> getRequisitions(@RequestParam(required = false) RequisitionStatus status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);

        PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(ApiResponse.success("Purchase requisitions retrieved", procurementService.getRequisitions(status, pageable)));
    }

    @GetMapping("/requisitions/{requisitionId}")
    @PreAuthorize("hasAnyRole('PROCUREMENT_STORES', 'ACCOUNTANT', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PurchaseRequisitionResponse>> getRequisitionById(@PathVariable UUID requisitionId) {
        return ResponseEntity.ok(ApiResponse.success("Purchase requisition details retrieved", procurementService.getRequisitionById(requisitionId)));
    }

    @PutMapping("/requisitions/{requisitionId}/budget")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<PurchaseRequisitionResponse>> formulateBudget(
            @PathVariable UUID requisitionId,
            @Valid @RequestBody FormulatePurchaseBudgetRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser accountant = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Purchase budget sent to Super Admin for approval", procurementService.formulateBudgetByAccountant(requisitionId, request, accountant)));
    }

    @PatchMapping("/requisitions/{requisitionId}/approve")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PurchaseRequisitionResponse>> reviewBySuperAdmin(
            @PathVariable UUID requisitionId,
            @Valid @RequestBody AdminApprovalRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser superAdmin = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Super Admin review recorded", procurementService.reviewRequisitionBySuperAdmin(requisitionId, request, superAdmin)));
    }

    @PostMapping("/requisitions/{requisitionId}/disburse")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<PurchaseRequisitionResponse>> disburseFunds(
            @PathVariable UUID requisitionId,
            @RequestParam PaymentMethod method,
            @RequestParam(required = false) String manualRef,
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser accountant = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Procurement funds disbursed", procurementService.disburseRequisitionFunds(requisitionId, method, manualRef, accountant)));
    }

    @PatchMapping("/requisitions/{requisitionId}/receive-stock")
    @PreAuthorize("hasRole('PROCUREMENT_STORES')")
    public ResponseEntity<ApiResponse<PurchaseRequisitionResponse>> receiveStock(@PathVariable UUID requisitionId) {
        return ResponseEntity.ok(ApiResponse.success("Items received into store inventory", procurementService.receiveStockIntoStore(requisitionId)));
    }
    @PatchMapping("/requisitions/{requisitionId}/mark-failed")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PurchaseRequisitionResponse>> markRequisitionPayoutFailed(
            @PathVariable UUID requisitionId,
            @Valid @RequestBody MarkPayoutFailedRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                "Requisition payout marked as failed after M-Pesa portal verification",
                procurementService.markRequisitionPayoutFailed(requisitionId, request)));
    }

    @PatchMapping("/requisitions/{requisitionId}/confirm-paid")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PurchaseRequisitionResponse>> confirmRequisitionPaid(
            @PathVariable UUID requisitionId,
            @Valid @RequestBody ConfirmPayoutPaidRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                "Requisition payout confirmed as paid",
                procurementService.confirmRequisitionDisbursed(requisitionId, request)));
    }
}
