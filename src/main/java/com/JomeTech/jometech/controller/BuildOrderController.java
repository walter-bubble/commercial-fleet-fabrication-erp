package com.JomeTech.jometech.controller;

import com.JomeTech.jometech.dto.request.AdvanceStageRequest;
import com.JomeTech.jometech.dto.request.CreateBuildOrderRequest;
import com.JomeTech.jometech.dto.request.QuoteOrderRequest;
import com.JomeTech.jometech.dto.response.BuildMilestoneResponse;
import com.JomeTech.jometech.dto.response.BuildOrderResponse;
import com.JomeTech.jometech.dto.response.PaymentMilestoneResponse;
import com.JomeTech.jometech.enums.OrderStatus;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.model.BuildMilestone;
import com.JomeTech.jometech.model.BuildOrder;
import com.JomeTech.jometech.repository.BuildMilestoneRepository;
import com.JomeTech.jometech.repository.BuildOrderRepository;
import com.JomeTech.jometech.repository.OrderPaymentMilestoneRepository;
import com.JomeTech.jometech.service.BuildOrderService;
import com.JomeTech.jometech.service.PaymentProcessingService;
import com.JomeTech.jometech.service.PdfDocumentService;
import com.JomeTech.jometech.util.CurrentUserProvider;
import com.walter.toolkit.security_starter.exception.ApiException;
import com.walter.toolkit.security_starter.response.ApiResponse;
import com.walter.toolkit.security_starter.user.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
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
    private final BuildMilestoneRepository buildMilestoneRepository;
    private final OrderPaymentMilestoneRepository paymentMilestoneRepository;
    private final PaymentProcessingService paymentProcessingService;

    @PostMapping
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ApiResponse<BuildOrderResponse>> placeOrder(@Valid @RequestBody CreateBuildOrderRequest request, @AuthenticationPrincipal CustomUserDetails principal) {
        AppUser client = currentUserProvider.getCurrentUser(principal);
        BuildOrderResponse order = buildOrderService.createClientOrder(request, client);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Order submitted successfully", order));
    }

    @GetMapping("/my-orders")
    @PreAuthorize("hasRole('CLIENT')")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<BuildOrderResponse>>> getClientOrders(@AuthenticationPrincipal CustomUserDetails principal) {
        AppUser client = currentUserProvider.getCurrentUser(principal);
        List<BuildOrderResponse> orders = buildOrderRepository.findByClientIdOrderByCreatedAtDesc(client.getId())
                .stream()
                .map(buildOrderService::mapToResponse)
                .toList();

        return ResponseEntity.ok(ApiResponse.success("Client orders retrieved", orders)); // [CHANGED] Pass 'orders' DTO list
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SALES_ADMIN', 'WORKSHOP_FOREMAN', 'PROCUREMENT_STORES', 'ACCOUNTANT')")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Page<BuildOrderResponse>>> getAllOrders(@RequestParam(required = false) OrderStatus status,
                                                                               @RequestParam(defaultValue = "0") int page,
                                                                               @RequestParam(defaultValue = "20") int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<BuildOrder> orderPage = (status != null)
                ? buildOrderRepository.findByStatus(status, pageable)
                : buildOrderRepository.findAll(pageable);

        return ResponseEntity.ok(ApiResponse.success("Orders retrieved", orderPage.map(buildOrderService::mapToResponse)));
    }
    @GetMapping("/{orderId}")
    @PreAuthorize("isAuthenticated()")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<BuildOrderResponse>> getOrderById(@PathVariable UUID orderId, @AuthenticationPrincipal CustomUserDetails principal) {
        AppUser currentUser = currentUserProvider.getCurrentUser(principal);
        BuildOrder order = findOrderWithOwnershipCheck(orderId, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Order details retrieved", buildOrderService.mapToResponse(order)));
    }

    @GetMapping("/{orderId}/milestones")
    @PreAuthorize("isAuthenticated()")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<PaymentMilestoneResponse>>> getOrderMilestones(@PathVariable UUID orderId, @AuthenticationPrincipal CustomUserDetails principal) {
        AppUser currentUser = currentUserProvider.getCurrentUser(principal);
        findOrderWithOwnershipCheck(orderId, currentUser);
        List<PaymentMilestoneResponse> milestones = paymentMilestoneRepository.findByBuildOrderIdOrderByCreatedAtAsc(orderId)
                .stream()
                .map(paymentProcessingService::mapToResponse)
                .toList();
        return ResponseEntity.ok(ApiResponse.success("Order payment milestones retrieved", milestones));
    }

    @GetMapping("/{orderId}/stages")
    @PreAuthorize("isAuthenticated()")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<BuildMilestoneResponse>>> getOrderStageHistory(@PathVariable UUID orderId, @AuthenticationPrincipal CustomUserDetails principal) {
        AppUser currentUser = currentUserProvider.getCurrentUser(principal);
        findOrderWithOwnershipCheck(orderId, currentUser);
        List<BuildMilestoneResponse> stages = buildMilestoneRepository.findByBuildOrderIdOrderByCompletedAtAsc(orderId)
                .stream()
                .map(m -> new BuildMilestoneResponse(
                        m.getId(),
                        orderId,
                        m.getStage().name(),
                        m.getForemanNotes(),
                        m.getProgressPhotoUrls(),
                        m.getUpdatedBy().getFullName(),
                        m.getCompletedAt()
                ))
                .toList();
        return ResponseEntity.ok(ApiResponse.success("Fabrication stage history retrieved", stages));
    }

    @PostMapping("/{orderId}/quote")
    @PreAuthorize("hasAnyRole('SALES_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BuildOrderResponse>> quoteOrder(@PathVariable UUID orderId, @Valid @RequestBody QuoteOrderRequest request, @AuthenticationPrincipal CustomUserDetails principal) {
        AppUser salesAdmin = currentUserProvider.getCurrentUser(principal);
        BuildOrderResponse quoted = buildOrderService.quoteOrderAndGenerateMilestones(orderId, request, salesAdmin);
        return ResponseEntity.ok(ApiResponse.success("Quote and payment milestones generated", quoted));
    }

    @PostMapping(value = "/{orderId}/stages", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('WORKSHOP_FOREMAN')")
    public ResponseEntity<ApiResponse<BuildMilestoneResponse>> advanceStage(@PathVariable UUID orderId, @Valid @RequestPart("data") AdvanceStageRequest request, @RequestPart(value = "photos", required = false) List<MultipartFile> photos, @AuthenticationPrincipal CustomUserDetails principal) {
        AppUser foreman = currentUserProvider.getCurrentUser(principal);
        BuildMilestoneResponse milestone = buildOrderService.advanceFabricationStage(orderId, request, photos, foreman);
        return ResponseEntity.ok(ApiResponse.success("Fabrication stage updated", milestone));
    }
    @PatchMapping("/{orderId}/deliver")
    @PreAuthorize("hasAnyRole('SALES_ADMIN', 'WORKSHOP_FOREMAN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BuildOrderResponse>> markDelivered(@PathVariable UUID orderId) {
        return ResponseEntity.ok(ApiResponse.success("Order marked as delivered", buildOrderService.markOrderDelivered(orderId)));
    }

    // [ADDED] Cancel order (Client for own unstarted order, or Sales/Super Admin)
    @PatchMapping("/{orderId}/cancel")
    @PreAuthorize("hasAnyRole('CLIENT', 'SALES_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BuildOrderResponse>> cancelOrder(
            @PathVariable UUID orderId,
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser requester = currentUserProvider.getCurrentUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Order cancelled", buildOrderService.cancelOrder(orderId, requester)));
    }

    @GetMapping("/{orderId}/proforma-pdf")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> downloadProformaPdf(@PathVariable UUID orderId,@AuthenticationPrincipal CustomUserDetails principal) {
        AppUser currentUser = currentUserProvider.getCurrentUser(principal);
        byte[] pdfBytes = pdfDocumentService.generateOrderProformaPdf(orderId,currentUser);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=Proforma-Invoice-" + orderId + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }
    private BuildOrder findOrderWithOwnershipCheck(UUID orderId, AppUser currentUser) {
        BuildOrder order = buildOrderRepository.findById(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Build order not found"));
        if (currentUser.getRoles().contains("CLIENT") && !order.getClient().getId().equals(currentUser.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "You are not authorized to access this order");
        }
        return order;
    }
}
