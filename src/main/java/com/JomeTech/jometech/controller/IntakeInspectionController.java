package com.JomeTech.jometech.controller;

import com.JomeTech.jometech.dto.request.IntakeInspectionRequest;
import com.JomeTech.jometech.dto.response.IntakeInspectionResponse;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.service.IntakeInspectionService;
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
@RequestMapping("/api/inspections")
@RequiredArgsConstructor
public class IntakeInspectionController {

    private final IntakeInspectionService intakeInspectionService;
    private final CurrentUserProvider currentUserProvider;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('WORKSHOP_FOREMAN')")
    public ResponseEntity<ApiResponse<IntakeInspectionResponse>> recordInspection(
            @Valid @RequestPart("data") IntakeInspectionRequest request,
            @RequestPart(value = "photos", required = false) List<MultipartFile> photos,
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser foreman = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Vehicle intake inspection recorded", intakeInspectionService.recordIntakeInspection(request, photos, foreman)));
    }

    @GetMapping("/orders/{orderId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<IntakeInspectionResponse>> getOrderInspection(
            @PathVariable UUID orderId,
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser currentUser = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Order intake inspection retrieved", intakeInspectionService.getByBuildOrderId(orderId, currentUser)));
    }

    @GetMapping("/repairs/{repairId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<IntakeInspectionResponse>> getRepairInspection(
            @PathVariable UUID repairId,
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser currentUser = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Repair intake inspection retrieved", intakeInspectionService.getByRepairRequestId(repairId, currentUser)));
    }
}
