package com.JomeTech.jometech.controller;

import com.JomeTech.jometech.dto.request.CreateRepairRequest;
import com.JomeTech.jometech.dto.request.InitiateMpesaPaymentRequest;
import com.JomeTech.jometech.dto.request.QuoteOrderRequest;
import com.JomeTech.jometech.dto.request.VerifyEftPaymentRequest;
import com.JomeTech.jometech.dto.response.PaymentMilestoneResponse;
import com.JomeTech.jometech.dto.response.RepairRequestResponse;
import com.JomeTech.jometech.enums.OrderStatus;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.model.OrderPaymentMilestone;
import com.JomeTech.jometech.model.RepairRequest;
import com.JomeTech.jometech.service.PaymentProcessingService;
import com.JomeTech.jometech.service.RepairRequestService;
import com.JomeTech.jometech.util.CurrentUserProvider;
import com.walter.toolkit.security_starter.response.ApiResponse;
import com.walter.toolkit.security_starter.user.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class RepairAndPaymentController {

    private final RepairRequestService repairRequestService;
    private final PaymentProcessingService paymentProcessingService;
    private final CurrentUserProvider currentUserProvider;

    @PostMapping(value = "/repairs", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ApiResponse<RepairRequestResponse>> submitRepair( // [CHANGED] Returns DTO
                                                                            @Valid @RequestPart("data") CreateRepairRequest request,
                                                                            @RequestPart(value = "photos", required = false) List<MultipartFile> photos,
                                                                            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser client = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Repair request submitted", repairRequestService.submitRepairRequest(request, photos, client)));
    }

    // [ADDED] Client's own repair history
    @GetMapping("/repairs/my-repairs")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ApiResponse<List<RepairRequestResponse>>> getClientRepairs(
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser client = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Client repairs retrieved", repairRequestService.getClientRepairs(client)));
    }

    // [ADDED] Paginated workshop repair queue for staff roles
    @GetMapping("/repairs")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SALES_ADMIN', 'WORKSHOP_FOREMAN', 'PROCUREMENT_STORES', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<Page<RepairRequestResponse>>> getAllRepairs(@RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(ApiResponse.success("Repairs retrieved", repairRequestService.getAllRepairs(status, pageable)));
    }

    // [ADDED] Single repair detail
    @GetMapping("/repairs/{repairId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RepairRequestResponse>> getRepairById(
            @PathVariable UUID repairId,
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser currentUser = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Repair details retrieved", repairRequestService.getRepairById(repairId, currentUser)));
    }

    // [ADDED] Payment milestones for a repair request
    @GetMapping("/repairs/{repairId}/milestones")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<PaymentMilestoneResponse>>> getRepairMilestones(
            @PathVariable UUID repairId,
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser currentUser = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.ok(ApiResponse.success(
                "Repair payment milestones retrieved",
                repairRequestService.getRepairMilestones(repairId, currentUser, paymentProcessingService)
        ));
    }

    // [ADDED] Quote repair & generate staged payment milestones
    @PostMapping("/repairs/{repairId}/quote")
    @PreAuthorize("hasAnyRole('SALES_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RepairRequestResponse>> quoteRepair(
            @PathVariable UUID repairId,
            @Valid @RequestBody QuoteOrderRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser assessor = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Repair quoted and payment milestones generated", repairRequestService.quoteRepairAndGenerateMilestones(repairId, request, assessor)));
    }

    // [ADDED] Update repair execution status
    @PatchMapping("/repairs/{repairId}/status")
    @PreAuthorize("hasAnyRole('WORKSHOP_FOREMAN', 'SALES_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RepairRequestResponse>> updateRepairStatus(
            @PathVariable UUID repairId,
            @RequestParam OrderStatus nextStatus) {

        return ResponseEntity.ok(ApiResponse.success("Repair status updated", repairRequestService.updateRepairProgressStatus(repairId, nextStatus)));
    }

    @PostMapping("/payments/mpesa/stk-push")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ApiResponse<PaymentMilestoneResponse>> initiateMpesaPayment(
            @Valid @RequestBody InitiateMpesaPaymentRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) { // [CHANGED] Resolved securely via @AuthenticationPrincipal

        AppUser client = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.ok(ApiResponse.success("M-Pesa STK Push sent to your phone", paymentProcessingService.initiateMpesaStkPush(request, client)));
    }

    @PostMapping(value = "/payments/{milestoneId}/eft-slip", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ApiResponse<PaymentMilestoneResponse>> uploadEftSlip(
            @PathVariable UUID milestoneId,
            @RequestParam("bankReference") String bankReference,
            @RequestPart("slip") MultipartFile slipFile,
            @AuthenticationPrincipal CustomUserDetails principal) { // [CHANGED] Resolved securely via @AuthenticationPrincipal

        AppUser client = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Bank EFT slip uploaded for Accountant verification", paymentProcessingService.uploadBankEftSlip(milestoneId, bankReference, slipFile, client)));
    }

    @PatchMapping("/payments/{milestoneId}/verify-eft")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<PaymentMilestoneResponse>> verifyEftPayment(
            @PathVariable UUID milestoneId,
            @Valid @RequestBody VerifyEftPaymentRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser accountant = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Bank EFT payment verification updated", paymentProcessingService.verifyBankEftPayment(milestoneId, request, accountant)));
    }
}
