package com.JomeTech.jometech.controller;

import com.JomeTech.jometech.dto.request.AdminApprovalRequest;
import com.JomeTech.jometech.dto.request.CreatePurchaseRequisitionRequest;
import com.JomeTech.jometech.dto.request.FormulatePurchaseBudgetRequest;
import com.JomeTech.jometech.dto.request.IssueMaterialRequest;
import com.JomeTech.jometech.enums.PaymentMethod;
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
    private final InventoryItemRepository inventoryItemRepository;
    private final CurrentUserProvider currentUserProvider;

    @GetMapping("/inventory/low-stock")
    @PreAuthorize("hasAnyRole('PROCUREMENT_STORES', 'ACCOUNTANT', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<InventoryItem>>> getLowStockItems() {
        return ResponseEntity.ok(ApiResponse.success("Low stock items", inventoryItemRepository.findLowStockItems()));
    }

    @PostMapping("/inventory/issue")
    @PreAuthorize("hasRole('PROCUREMENT_STORES')")
    public ResponseEntity<ApiResponse<MaterialIssue>> issueMaterial(@Valid @RequestBody IssueMaterialRequest request, @AuthenticationPrincipal CustomUserDetails principal) {
        AppUser stores = currentUserProvider.getCurrentUser(principal);
        MaterialIssue issue = procurementService.issueMaterialToJob(request, stores);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Material issued to job", issue));
    }

    @PostMapping("/requisitions")
    @PreAuthorize("hasRole('PROCUREMENT_STORES')")
    public ResponseEntity<ApiResponse<PurchaseRequisition>> createRequisition(@Valid @RequestBody CreatePurchaseRequisitionRequest request, @AuthenticationPrincipal CustomUserDetails principal) {
        AppUser stores = currentUserProvider.getCurrentUser(principal);
        PurchaseRequisition req = procurementService.createRequisitionByStores(request, stores);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Purchase requisition submitted to Finance", req));
    }

    @PutMapping("/requisitions/{requisitionId}/budget")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<PurchaseRequisition>> formulateBudget(@PathVariable UUID requisitionId, @Valid @RequestBody FormulatePurchaseBudgetRequest request, @AuthenticationPrincipal CustomUserDetails principal) {
        AppUser accountant = currentUserProvider.getCurrentUser(principal);
        PurchaseRequisition req = procurementService.formulateBudgetByAccountant(requisitionId, request, accountant);
        return ResponseEntity.ok(ApiResponse.success("Purchase budget sent to Super Admin for approval", req));
    }

    @PatchMapping("/requisitions/{requisitionId}/approve")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PurchaseRequisition>> reviewBySuperAdmin(@PathVariable UUID requisitionId, @Valid @RequestBody AdminApprovalRequest request, @AuthenticationPrincipal CustomUserDetails principal) {
        AppUser superAdmin = currentUserProvider.getCurrentUser(principal);
        PurchaseRequisition req = procurementService.reviewRequisitionBySuperAdmin(requisitionId, request, superAdmin);
        return ResponseEntity.ok(ApiResponse.success("Super Admin review recorded", req));
    }

    @PostMapping("/requisitions/{requisitionId}/disburse")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<PurchaseRequisition>> disburseFunds(@PathVariable UUID requisitionId, @RequestParam PaymentMethod method, @RequestParam(required = false) String manualRef, @AuthenticationPrincipal CustomUserDetails principal) {
        AppUser accountant = currentUserProvider.getCurrentUser(principal);
        PurchaseRequisition req = procurementService.disburseRequisitionFunds(requisitionId, method, manualRef, accountant);
        return ResponseEntity.ok(ApiResponse.success("Procurement funds disbursed", req));
    }

    @PatchMapping("/requisitions/{requisitionId}/receive-stock")
    @PreAuthorize("hasRole('PROCUREMENT_STORES')")
    public ResponseEntity<ApiResponse<PurchaseRequisition>> receiveStock(@PathVariable UUID requisitionId) {
        PurchaseRequisition req = procurementService.receiveStockIntoStore(requisitionId);
        return ResponseEntity.ok(ApiResponse.success("Items received into store inventory", req));
    }
}
