package com.JomeTech.jometech.service;

import com.JomeTech.jometech.dto.request.*;
import com.JomeTech.jometech.enums.*;
import com.JomeTech.jometech.model.*;
import com.JomeTech.jometech.repository.*;
import com.walter.toolkit.security_starter.exception.ApiException;
import lombok.RequiredArgsConstructor;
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

    private static final SecureRandom RANDOM = new SecureRandom();

    @Transactional
    public BuildOrder createClientOrder(CreateBuildOrderRequest request, AppUser client) {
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
        } else if (request.customVehicleModel() != null && request.customVehicleModel().isBlank()) {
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
        return buildOrderRepository.save(order);
    }

    @Transactional
    public BuildOrder quoteOrderAndGenerateMilestones(UUID orderId, QuoteOrderRequest request, AppUser salesAdmin) {
        BuildOrder order = buildOrderRepository.findById(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Build order not found"));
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
        return savedOrder;
    }

    @Transactional
    public BuildMilestone advanceFabricationStage(UUID orderId, AdvanceStageRequest request, List<MultipartFile> progressPhotos, AppUser foreman) {
        BuildOrder order = buildOrderRepository.findById(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Build order not found"));
        if (order.getStatus() == OrderStatus.QUOTE_REQUESTED || order.getStatus() == OrderStatus.AWAITING_DEPOSIT) {
            throw new ApiException(HttpStatus.FORBIDDEN, "DEPOSIT_NOT_PAID", "Can't start fabrication until client's initial deposit is confirmed");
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
        return buildMilestoneRepository.save(milestone);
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