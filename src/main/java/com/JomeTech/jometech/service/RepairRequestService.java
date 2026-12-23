package com.JomeTech.jometech.service;

import com.JomeTech.jometech.dto.request.CreateRepairRequest;
import com.JomeTech.jometech.dto.request.MilestonePlanItem;
import com.JomeTech.jometech.dto.request.QuoteOrderRequest;
import com.JomeTech.jometech.dto.response.PaymentMilestoneResponse;
import com.JomeTech.jometech.dto.response.RepairRequestResponse;
import com.JomeTech.jometech.enums.OrderStatus;
import com.JomeTech.jometech.enums.PaymentStatus;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.model.OrderPaymentMilestone;
import com.JomeTech.jometech.model.RepairRequest;
import com.JomeTech.jometech.repository.OrderPaymentMilestoneRepository;
import com.JomeTech.jometech.repository.RepairRequestRepository;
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
public class RepairRequestService {

    private final RepairRequestRepository repairRequestRepository;
    private final CloudinaryStorageService cloudinaryStorageService;
    private final OrderPaymentMilestoneRepository paymentMilestoneRepository;
    private static final SecureRandom RANDOM = new SecureRandom();

    @Transactional
    @Auditable(action = "SUBMIT_REPAIR_REQUEST")
    public RepairRequestResponse submitRepairRequest(CreateRepairRequest request, List<MultipartFile>damagePhotos, AppUser client){
        boolean hasReg = request.registrationNumber() !=null && !request.registrationNumber().isBlank();
        boolean hasChassis = request.chassisNumber() !=null && !request.chassisNumber().isBlank();
        if(!hasReg && !hasChassis){
            throw new ApiException(HttpStatus.BAD_REQUEST,"VEHICLE_ID_REQUIRED","Provide either vehicle registration number or chassis number");
        }
        String repairNumber = generateUniqueRepairNumber();
        List<String>photoUrls = cloudinaryStorageService.uploadMultipleFiles(damagePhotos,"repairs/" + repairNumber);

        RepairRequest repair = new RepairRequest();
        repair.setRepairNumber(repairNumber);
        repair.setClient(client);
        repair.setVehicleModel(request.vehicleModel().trim());
        repair.setRegistrationNumber(hasReg ? request.registrationNumber().toUpperCase().trim():null);
        repair.setChassisNumber(hasChassis ? request.chassisNumber().toUpperCase().trim():null);
        repair.setRepairCategories(request.repairCategories());
        repair.setProblemDescription(request.problemDescription().trim());
        repair.setDamagePhotoUrls(photoUrls);
        repair.setStatus(OrderStatus.QUOTE_REQUESTED);

        return mapToResponse(repairRequestRepository.save(repair));
    }
    @Transactional
    @Auditable(action = "QUOTE_REPAIR_REQUEST")
    public RepairRequestResponse quoteRepairAndGenerateMilestones(UUID repairId, QuoteOrderRequest request, AppUser assessor) {
        RepairRequest repair = repairRequestRepository.findById(repairId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REPAIR_NOT_FOUND", "Repair request not found"));

        if (repair.getStatus() != OrderStatus.QUOTE_REQUESTED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REPAIR_STATE", "Only repairs in QUOTE_REQUESTED state can be quoted");
        }

        int totalPercentage = request.milestones().stream()
                .mapToInt(MilestonePlanItem::percentage)
                .sum();
        if (totalPercentage != 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_MILESTONE_PERCENTAGE", "Milestone percentages must sum up to exactly 100%");
        }

        repair.setQuotedAmount(request.totalQuotedAmount());
        repair.setAssessedBy(assessor);
        repair.setStatus(OrderStatus.AWAITING_DEPOSIT);
        RepairRequest savedRepair = repairRequestRepository.save(repair);

        for (MilestonePlanItem plan : request.milestones()) {
            BigDecimal amountDue = request.totalQuotedAmount()
                    .multiply(BigDecimal.valueOf(plan.percentage()))
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

            OrderPaymentMilestone milestone = new OrderPaymentMilestone();
            milestone.setRepairRequest(savedRepair);
            milestone.setMilestoneName(plan.milestoneName());
            milestone.setPercentage(plan.percentage());
            milestone.setAmountDue(amountDue);
            milestone.setPaymentStatus(PaymentStatus.PENDING);
            paymentMilestoneRepository.save(milestone);
        }

        return mapToResponse(savedRepair);
    }


    @Transactional
    @Auditable(action = "UPDATE_REPAIR_STATUS")
    public RepairRequestResponse updateRepairProgressStatus(UUID repairId, OrderStatus nextStatus) {
        RepairRequest repair = repairRequestRepository.findById(repairId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REPAIR_NOT_FOUND", "Repair request not found"));

        if (repair.getStatus() == OrderStatus.CANCELLED || repair.getStatus() == OrderStatus.DELIVERED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "REPAIR_CLOSED", "Cannot update status of a closed or delivered repair");
        }
        if (repair.getStatus() == OrderStatus.QUOTE_REQUESTED || repair.getStatus() == OrderStatus.AWAITING_DEPOSIT) {
            throw new ApiException(HttpStatus.FORBIDDEN, "DEPOSIT_NOT_PAID", "Cannot start repair work until initial deposit is confirmed");
        }
        OrderStatus current = repair.getStatus();
        boolean validTransition = (current == OrderStatus.DEPOSIT_PAID && nextStatus == OrderStatus.IN_PROGRESS)
                || (current == OrderStatus.IN_PROGRESS && (nextStatus == OrderStatus.COMPLETED_AWAITING_BALANCE || nextStatus == OrderStatus.READY_FOR_RELEASE))
                || (current == OrderStatus.READY_FOR_RELEASE && nextStatus == OrderStatus.DELIVERED);

        if (!validTransition) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_REPAIR_TRANSITION",
                    "Cannot transition repair from " + current.name() + " to " + nextStatus.name()
            );
        }


        if (nextStatus == OrderStatus.COMPLETED_AWAITING_BALANCE || nextStatus == OrderStatus.READY_FOR_RELEASE) {
            BigDecimal totalPaid = paymentMilestoneRepository.sumPaidAmountByRepairRequestId(repair.getId());
            if (totalPaid.compareTo(repair.getQuotedAmount()) >= 0) {
                repair.setStatus(OrderStatus.READY_FOR_RELEASE);
            } else {
                repair.setStatus(OrderStatus.COMPLETED_AWAITING_BALANCE);
            }
        } else if (nextStatus == OrderStatus.DELIVERED) {
            if (repair.getStatus() != OrderStatus.READY_FOR_RELEASE) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "NOT_READY_FOR_RELEASE", "Repair must be 100% paid before delivery");
            }
            repair.setStatus(OrderStatus.DELIVERED);
        } else {
            repair.setStatus(nextStatus);
        }

        return mapToResponse(repairRequestRepository.save(repair));
    }
    @Transactional(readOnly = true)
    public List<RepairRequestResponse> getClientRepairs(AppUser client) {
        return repairRequestRepository.findByClientIdOrderByCreatedAtDesc(client.getId())
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<RepairRequestResponse> getAllRepairs(OrderStatus status, Pageable pageable) {
        Page<RepairRequest> page = (status != null)
                ? repairRequestRepository.findByStatus(status, pageable)
                : repairRequestRepository.findAll(pageable);
        return page.map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public RepairRequestResponse getRepairById(UUID repairId, AppUser currentUser) {
        RepairRequest repair = findRepairWithOwnershipCheck(repairId, currentUser);
        return mapToResponse(repair);
    }

    // [ADDED] Payment milestones for a specific repair
    @Transactional(readOnly = true)
    public List<PaymentMilestoneResponse> getRepairMilestones(UUID repairId, AppUser currentUser, PaymentProcessingService paymentService) {
        findRepairWithOwnershipCheck(repairId, currentUser);
        return paymentMilestoneRepository.findByRepairRequestIdOrderByCreatedAtAsc(repairId)
                .stream()
                .map(paymentService::mapToResponse)
                .toList();
    }

    private RepairRequest findRepairWithOwnershipCheck(UUID repairId, AppUser currentUser) {
        RepairRequest repair = repairRequestRepository.findById(repairId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REPAIR_NOT_FOUND", "Repair request not found"));
        if (currentUser.getRoles().contains("CLIENT") && !repair.getClient().getId().equals(currentUser.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "You are not authorized to access this repair request");
        }
        return repair;
    }

    public RepairRequestResponse mapToResponse(RepairRequest r) {
        List<String> categoryNames = r.getRepairCategories().stream()
                .map(Enum::name)
                .toList();

        return new RepairRequestResponse(
                r.getId(),
                r.getRepairNumber(),
                r.getClient().getId(),
                r.getClient().getFullName(),
                r.getVehicleModel(),
                r.getRegistrationNumber(),
                r.getChassisNumber(),
                categoryNames,
                r.getProblemDescription(),
                r.getDamagePhotoUrls(),
                r.getQuotedAmount(),
                r.getStatus().name(),
                r.getCreatedAt(),
                r.getUpdatedAt()
        );
    }

    private String generateUniqueRepairNumber(){
        String datePart = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String candidate;
        do{
            candidate = "JOM-REP-" + datePart + "-" + String.format("%04d",RANDOM.nextInt(10000));
        }while(repairRequestRepository.existsByRepairNumber(candidate));
        return candidate;
    }
}
