package com.JomeTech.jometech.controller;

import com.JomeTech.jometech.dto.request.AdvanceStageRequest;
import com.JomeTech.jometech.dto.request.CreateBuildOrderRequest;
import com.JomeTech.jometech.dto.request.QuoteOrderRequest;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.model.BuildMilestone;
import com.JomeTech.jometech.model.BuildOrder;
import com.JomeTech.jometech.repository.BuildOrderRepository;
import com.JomeTech.jometech.service.BuildOrderService;
import com.JomeTech.jometech.service.PdfDocumentService;
import com.JomeTech.jometech.util.CurrentUserProvider;
import com.walter.toolkit.security_starter.response.ApiResponse;
import com.walter.toolkit.security_starter.user.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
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
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class BuildOrderController {

    private final BuildOrderService buildOrderService;
    private final BuildOrderRepository buildOrderRepository;
    private final PdfDocumentService pdfDocumentService;
    private final CurrentUserProvider currentUserProvider;

    @PostMapping
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ApiResponse<BuildOrder>> placeOrder(@Valid @RequestBody CreateBuildOrderRequest request, @AuthenticationPrincipal CustomUserDetails principal) {
        AppUser client = currentUserProvider.getCurrentUser(principal);
        BuildOrder order = buildOrderService.createClientOrder(request, client);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Order submitted successfully", order));
    }

    @GetMapping("/my-orders")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ApiResponse<List<BuildOrder>>> getClientOrders(@AuthenticationPrincipal CustomUserDetails principal) {
        AppUser client = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Client orders retrieved",
                buildOrderRepository.findByClientIdOrderByCreatedAtDesc(client.getId())));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SALES_ADMIN', 'WORKSHOP_FOREMAN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<List<BuildOrder>>> getAllOrders() {
        return ResponseEntity.ok(ApiResponse.success("All orders retrieved", buildOrderRepository.findAllByOrderByCreatedAtDesc()));
    }

    @PostMapping("/{orderId}/quote")
    @PreAuthorize("hasAnyRole('SALES_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BuildOrder>> quoteOrder(@PathVariable UUID orderId, @Valid @RequestBody QuoteOrderRequest request, @AuthenticationPrincipal CustomUserDetails principal) {
        AppUser salesAdmin = currentUserProvider.getCurrentUser(principal);
        BuildOrder quoted = buildOrderService.quoteOrderAndGenerateMilestones(orderId, request, salesAdmin);
        return ResponseEntity.ok(ApiResponse.success("Quote and payment milestones generated", quoted));
    }

    @PostMapping(value = "/{orderId}/stages", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('WORKSHOP_FOREMAN')")
    public ResponseEntity<ApiResponse<BuildMilestone>> advanceStage(@PathVariable UUID orderId, @Valid @RequestPart("data") AdvanceStageRequest request, @RequestPart(value = "photos", required = false) List<MultipartFile> photos, @AuthenticationPrincipal CustomUserDetails principal) {
        AppUser foreman = currentUserProvider.getCurrentUser(principal);
        BuildMilestone milestone = buildOrderService.advanceFabricationStage(orderId, request, photos, foreman);
        return ResponseEntity.ok(ApiResponse.success("Fabrication stage updated", milestone));
    }

    @GetMapping("/{orderId}/proforma-pdf")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> downloadProformaPdf(@PathVariable UUID orderId) {
        byte[] pdfBytes = pdfDocumentService.generateOrderProformaPdf(orderId);
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=JOME-TECH-Proforma-" + orderId + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }
}
