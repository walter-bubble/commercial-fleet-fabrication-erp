package com.JomeTech.jometech.service;

import com.JomeTech.jometech.dto.request.*;
import com.JomeTech.jometech.dto.response.BuildMilestoneResponse;
import com.JomeTech.jometech.dto.response.BuildOrderResponse;
import com.JomeTech.jometech.dto.response.OrderAddonResponse;
import com.JomeTech.jometech.dto.response.PaymentMilestoneResponse;
import com.JomeTech.jometech.enums.*;
import com.JomeTech.jometech.model.*;
import com.JomeTech.jometech.repository.*;
import com.walter.toolkit.security_starter.audit.Auditable;
import com.walter.toolkit.security_starter.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BuildOrderService {

    private final BuildOrderRepository buildOrderRepository;
    private final BodyTypeRepository bodyTypeRepository;
    private final ChassisModelRepository chassisModelRepository;
    private final ReadyMadeBodyRepository readyMadeBodyRepository;
    private final AddonOptionRepository addonOptionRepository;
    private final OrderPaymentMilestoneRepository paymentMilestoneRepository;
    private final BuildMilestoneRepository buildMilestoneRepository;
    private final CloudinaryStorageService cloudinaryStorageService;
    private final PaymentProcessingService paymentProcessingService;

    private static final SecureRandom RANDOM = new SecureRandom();

    @Transactional
    @Auditable(action = "CREATE_BUILD_ORDER")
    public BuildOrderResponse createClientOrder(CreateBuildOrderRequest request, AppUser client) {
        boolean hasReg = request.registrationNumber() != null && !request.registrationNumber().isBlank();
        boolean hasChassis = request.chassisNumber() != null && !request.chassisNumber().isBlank();
        if (!hasReg && !hasChassis) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VEHICLE_ID_REQUIRED", "Provide either vehicle registration number or chassis number");
        }
        BuildOrder order = new BuildOrder();
        order.setOrderNumber(generateUniqueOrderNumber(request.orderType()));
        order.setClient(client);
        order.setOrderType(request.orderType());
        if (request.chassisModelId() != null) {
            ChassisModel model = chassisModelRepository.findById(request.chassisModelId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CHASSIS_NOT_FOUND", "Selected chassis model not found"));
            order.setChassisModel(model);
        } else if (request.customVehicleModel() != null && !request.customVehicleModel().isBlank()) { // [CHANGED] Added !
            order.setCustomVehicleModel(request.customVehicleModel().trim());
        } else {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VEHICLE_MODEL_REQUIRED", "Select a chassis model or specify a custom vehicle model");
        }

        order.setRegistrationNumber(hasReg ? request.registrationNumber().toUpperCase().trim() : null);
        order.setChassisNumber(hasChassis ? request.chassisNumber().toUpperCase().trim() : null);
        order.setBodyColor(request.bodyColor().trim());
        order.setCabinColor(request.cabinColor() != null ? request.cabinColor().trim() : null);
        order.setAxleConfiguration(request.axleConfiguration() != null ? request.axleConfiguration() : AxleConfiguration.NONE);
        order.setAxleConfigurationNotes(request.axleConfigurationNotes());
        order.setDimensions(request.dimensions());
        order.setSteelGauge(request.steelGauge());

        if (request.orderType() == OrderType.READY_MADE_BODY) {
            if (request.readyMadeBodyId() == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "READY_MADE_ID_REQUIRED", "Select a ready made body from the stock");
            }
            ReadyMadeBody readyMadeBody = readyMadeBodyRepository.findById(request.readyMadeBodyId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "READY_MADE_BODY_NOT_FOUND", "Ready made body not found"));

            if (readyMadeBody.getStatus() != ReadyMadeBodyStatus.AVAILABLE) {
                throw new ApiException(HttpStatus.CONFLICT, "BODY_UNAVAILABLE", "This ready made body is no longer available");
            }
            readyMadeBody.setStatus(ReadyMadeBodyStatus.RESERVED);
            readyMadeBodyRepository.save(readyMadeBody);

            order.setReadyMadeBody(readyMadeBody);
            order.setBodyType(readyMadeBody.getBodyType());
            order.setTotalQuotedAmount(readyMadeBody.getPrice());
        } else if (request.orderType() == OrderType.NEW_BUILD) {
            if (request.bodyTypeId() == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "BODY_TYPE_REQUIRED", "Select a body type for a custom new build");
            }
            BodyType bodyType = bodyTypeRepository.findById(request.bodyTypeId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BODY_TYPE_NOT_FOUND", "Selected body type not found"));
            order.setBodyType(bodyType);
        } else {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ORDER_TYPE", "Use the repair end point for repair requests");
        }
        if (request.addons() != null && !request.addons().isEmpty()) {
            for (AddonSelectionItem item : request.addons()) {
                AddonOption option = addonOptionRepository.findById(item.addonOptionId())
                        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ADDON_NOT_FOUND", "Add-on option not found"));
                OrderAddon orderAddon = new OrderAddon();
                orderAddon.setBuildOrder(order);
                orderAddon.setAddonOption(option);
                orderAddon.setQuantity(item.quantity());
                orderAddon.setLockedUnitPrice(option.getUnitPrice());
                order.getAddons().add(orderAddon);
            }
        }
        order.setStatus(OrderStatus.QUOTE_REQUESTED);
        return mapToResponse(buildOrderRepository.save(order));
    }

    @Transactional
    @Auditable(action = "QUOTE_BUILD_ORDER")
    public BuildOrderResponse quoteOrderAndGenerateMilestones(UUID orderId, QuoteOrderRequest request, AppUser salesAdmin) {
        BuildOrder order = buildOrderRepository.findById(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Build order not found"));
        if(order.getStatus()!=OrderStatus.QUOTE_REQUESTED){
            throw new ApiException(HttpStatus.BAD_REQUEST,"INVALID_ORDER_STATUS","Only orders in QUOTE_REQUESTED state can be quoted");
        }
        int totalPercentage = request.milestones().stream()
                .mapToInt(MilestonePlanItem::percentage)
                .sum();
        if (totalPercentage != 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_MILESTONE_PERCENTAGE", "Milestone percentage must sum upto 100%");
        }
        order.setTotalQuotedAmount(request.totalQuotedAmount());
        order.setQuotedBySales(salesAdmin);
        order.setStatus(OrderStatus.AWAITING_DEPOSIT);
        BuildOrder savedOrder = buildOrderRepository.save(order);

        for (MilestonePlanItem plan : request.milestones()) {
            BigDecimal amountDue = request.totalQuotedAmount()
                    .multiply(BigDecimal.valueOf(plan.percentage()))
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

            OrderPaymentMilestone milestone = new OrderPaymentMilestone();
            milestone.setBuildOrder(savedOrder);
            milestone.setMilestoneName(plan.milestoneName());
            milestone.setPercentage(plan.percentage());
            milestone.setAmountDue(amountDue);
            milestone.setPaymentStatus(PaymentStatus.PENDING);
            paymentMilestoneRepository.save(milestone);
        }
        return mapToResponse(savedOrder);
    }

    @Transactional
    @Auditable(action = "ADVANCED_FABRICATION_STAGE")
    public BuildMilestoneResponse advanceFabricationStage(UUID orderId, AdvanceStageRequest request, List<MultipartFile> progressPhotos, AppUser foreman) {
        BuildOrder order = buildOrderRepository.findById(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Build order not found"));
        if(order.getStatus() == OrderStatus.CANCELLED || order.getStatus() == OrderStatus.DELIVERED){
            throw new ApiException(HttpStatus.BAD_REQUEST,"ORDER_CLOSED","Can't update stages on a cancelled or delivered order");
        }
        if (order.getStatus() == OrderStatus.QUOTE_REQUESTED || order.getStatus() == OrderStatus.AWAITING_DEPOSIT) {
            throw new ApiException(HttpStatus.FORBIDDEN, "DEPOSIT_NOT_PAID", "Can't start fabrication until client's initial deposit is confirmed");
        }
        if (order.getCurrentStage() == FabricationStage.READY_FOR_PICKUP) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "FINAL_STAGE_REACHED", "Order has already reached the final fabrication stage");
        }
        FabricationStage expectedNext = (order.getCurrentStage() == null)
                ? FabricationStage.CHASSIS_INTAKE
                : FabricationStage.values()[order.getCurrentStage().ordinal() + 1];

        if (request.nextStage() != expectedNext) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_STAGE_SEQUENCE",
                    "Stages cannot be skipped or reversed. Expected next stage: " + expectedNext.name()
            );
        }
        List<String> photoUrls = cloudinaryStorageService.uploadMultipleFiles(progressPhotos, "progress/" + order.getOrderNumber());
        BuildMilestone milestone = new BuildMilestone();
        milestone.setBuildOrder(order);
        milestone.setStage(request.nextStage());
        milestone.setForemanNotes(request.foremanNotes());
        milestone.setProgressPhotoUrls(photoUrls);
        milestone.setUpdatedBy(foreman);

        order.setCurrentStage(request.nextStage());
        if (request.nextStage() == FabricationStage.READY_FOR_PICKUP) {
            BigDecimal totalPaid = paymentMilestoneRepository.sumPaidAmountByBuildOrderId(order.getId());
            if (totalPaid.compareTo(order.getTotalQuotedAmount()) >= 0) {
                order.setStatus(OrderStatus.READY_FOR_RELEASE);
            } else {
                order.setStatus(OrderStatus.COMPLETED_AWAITING_BALANCE);
            }
        } else {
            order.setStatus(OrderStatus.IN_PROGRESS);
        }
        buildOrderRepository.save(order);
        BuildMilestone savedMilestone = buildMilestoneRepository.save(milestone);
        return new BuildMilestoneResponse(
                savedMilestone.getId(),
                order.getId(),
                savedMilestone.getStage().name(),
                savedMilestone.getForemanNotes(),
                savedMilestone.getProgressPhotoUrls(),
                foreman.getFullName(),
                savedMilestone.getCompletedAt()
        );
    }

    @Transactional
    @Auditable(action = "DELIVER_ORDER")
    public BuildOrderResponse markOrderDelivered(UUID orderId) {
        BuildOrder order = buildOrderRepository.findById(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Build order not found"));
        if (order.getStatus() != OrderStatus.READY_FOR_RELEASE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "NOT_READY_FOR_RELEASE", "Order must be in READY_FOR_RELEASE state (100% paid) before delivery");
        }
        order.setStatus(OrderStatus.DELIVERED);
        if (order.getReadyMadeBody() != null) {
            order.getReadyMadeBody().setStatus(ReadyMadeBodyStatus.SOLD);
        }
        return mapToResponse(buildOrderRepository.save(order));
    }

    @Transactional
    @Auditable(action = "CANCEL_ORDER")
    public BuildOrderResponse cancelOrder(UUID orderId, AppUser requester) {
        BuildOrder order = buildOrderRepository.findById(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Build order not found"));
        if (requester.getRoles().contains("CLIENT") && !order.getClient().getId().equals(requester.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "You can only cancel your own orders");
        }
        if (order.getStatus() != OrderStatus.QUOTE_REQUESTED && order.getStatus() != OrderStatus.AWAITING_DEPOSIT) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CANNOT_CANCEL_PAID_ORDER", "Orders with confirmed deposits or active fabrication cannot be cancelled directly");
        }
        order.setStatus(OrderStatus.CANCELLED);
        if (order.getReadyMadeBody() != null && order.getReadyMadeBody().getStatus() == ReadyMadeBodyStatus.RESERVED) {
            order.getReadyMadeBody().setStatus(ReadyMadeBodyStatus.AVAILABLE);
        }
        return mapToResponse(buildOrderRepository.save(order));
    }

    @Transactional(readOnly = true)
    public List<BuildOrderResponse> getClientOrders(AppUser client) {
        return buildOrderRepository.findByClientIdOrderByCreatedAtDesc(client.getId())
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<BuildOrderResponse> getAllOrders(OrderStatus status, Pageable pageable) {
        Page<BuildOrder> orderPage = (status != null)
                ? buildOrderRepository.findByStatus(status, pageable)
                : buildOrderRepository.findAll(pageable);
        return orderPage.map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public BuildOrderResponse getOrderById(UUID orderId, AppUser currentUser) {
        BuildOrder order = findOrderWithOwnershipCheck(orderId, currentUser);
        return mapToResponse(order);
    }

    @Transactional(readOnly = true)
    public List<PaymentMilestoneResponse> getOrderMilestones(UUID orderId, AppUser currentUser) {
        findOrderWithOwnershipCheck(orderId, currentUser);
        return paymentMilestoneRepository.findByBuildOrderIdOrderByCreatedAtAsc(orderId)
                .stream()
                .map(paymentProcessingService::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BuildMilestoneResponse> getOrderStageHistory(UUID orderId, AppUser currentUser) {
        findOrderWithOwnershipCheck(orderId, currentUser);
        return buildMilestoneRepository.findByBuildOrderIdOrderByCompletedAtAsc(orderId)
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
    }

    private BuildOrder findOrderWithOwnershipCheck(UUID orderId, AppUser currentUser) {
        BuildOrder order = buildOrderRepository.findById(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Build order not found"));
        if (currentUser.getRoles().contains("CLIENT") && !order.getClient().getId().equals(currentUser.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "You are not authorized to access this order");
        }
        return order;
    }


    public BuildOrderResponse mapToResponse(BuildOrder o) {
        String vehicleModel = (o.getChassisModel() != null) ? o.getChassisModel().getModelName() : o.getCustomVehicleModel();
        String bodyTypeName = (o.getBodyType() != null) ? o.getBodyType().getName() : null;
        List addonResponses = o.getAddons().stream()
                .map(a -> new OrderAddonResponse(
                        a.getId(),
                        a.getAddonOption().getId(),
                        a.getAddonOption().getName(),
                        a.getQuantity(),
                        a.getLockedUnitPrice(),
                        a.getLockedUnitPrice().multiply(BigDecimal.valueOf(a.getQuantity()))
                ))
                .toList();
        return new BuildOrderResponse(
                o.getId(),
                o.getOrderNumber(),
                o.getClient().getId(),
                o.getClient().getFullName(),
                o.getOrderType().name(),
                vehicleModel,
                o.getRegistrationNumber(),
                o.getChassisNumber(),
                bodyTypeName,
                o.getReadyMadeBody() != null ? o.getReadyMadeBody().getId() : null,
                o.getDimensions(),
                o.getSteelGauge(),
                o.getBodyColor(),
                o.getCabinColor(),
                o.getAxleConfiguration() != null ? o.getAxleConfiguration().name() : null,
                o.getAxleConfigurationNotes(),
                o.getTotalQuotedAmount(),
                o.getStatus().name(),
                o.getCurrentStage() != null ? o.getCurrentStage().name() : null,
                addonResponses,
                o.getCreatedAt(),
                o.getUpdatedAt()
        );
    }

    private String generateUniqueOrderNumber(OrderType orderType) {
        String prefix = (orderType == OrderType.READY_MADE_BODY) ? "JOM-RMB-" : "JOM-ORD-";
        String datePart = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String candidate;
        do{
            candidate = prefix + datePart + "-" + String.format("%04d", RANDOM.nextInt(10000));
            }while(buildOrderRepository.existsByOrderNumber(candidate));
        return candidate;

        }
}