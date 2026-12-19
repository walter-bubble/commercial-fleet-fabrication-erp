package com.JomeTech.jometech.controller;

import com.JomeTech.jometech.dto.request.CreateRepairRequest;
import com.JomeTech.jometech.dto.request.InitiateMpesaPaymentRequest;
import com.JomeTech.jometech.dto.request.VerifyEftPaymentRequest;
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
    public ResponseEntity<ApiResponse<RepairRequest>> submitRepair(@Valid @RequestPart("data") CreateRepairRequest request, @RequestPart(value = "photos", required = false) List<MultipartFile> photos, @AuthenticationPrincipal CustomUserDetails principal) {
        AppUser client = currentUserProvider.getCurrentUser(principal);
        RepairRequest repair = repairRequestService.submitRepairRequest(request, photos, client);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Repair request submitted", repair));
    }

    @PostMapping("/payments/mpesa/stk-push")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ApiResponse<OrderPaymentMilestone>> initiateMpesaPayment(@Valid @RequestBody InitiateMpesaPaymentRequest request) {
        OrderPaymentMilestone milestone = paymentProcessingService.initiateMpesaStkPush(request);
        return ResponseEntity.ok(ApiResponse.success("M-Pesa STK Push sent to your phone", milestone));
    }

    @PostMapping(value = "/payments/{milestoneId}/eft-slip", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ApiResponse<OrderPaymentMilestone>> uploadEftSlip(@PathVariable UUID milestoneId, @RequestParam("bankReference") String bankReference, @RequestPart("slip") MultipartFile slipFile) {
        OrderPaymentMilestone milestone = paymentProcessingService.uploadBankEftSlip(milestoneId, bankReference, slipFile);
        return ResponseEntity.ok(ApiResponse.success("Bank EFT slip uploaded for Accountant verification", milestone));
    }

    @PatchMapping("/payments/{milestoneId}/verify-eft")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<OrderPaymentMilestone>> verifyEftPayment(@PathVariable UUID milestoneId, @Valid @RequestBody VerifyEftPaymentRequest request, @AuthenticationPrincipal CustomUserDetails principal) {
        AppUser accountant = currentUserProvider.getCurrentUser(principal);
        OrderPaymentMilestone milestone = paymentProcessingService.verifyBankEftPayment(milestoneId, request, accountant);
        return ResponseEntity.ok(ApiResponse.success("Bank EFT payment verification updated", milestone));
    }
}
