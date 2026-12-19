package com.JomeTech.jometech.service;

import com.JomeTech.jometech.dto.request.IntakeInspectionRequest;
import com.JomeTech.jometech.dto.response.IntakeInspectionResponse;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.model.BuildOrder;
import com.JomeTech.jometech.model.IntakeInspection;
import com.JomeTech.jometech.model.RepairRequest;
import com.JomeTech.jometech.repository.BuildOrderRepository;
import com.JomeTech.jometech.repository.IntakeInspectionRepository;
import com.JomeTech.jometech.repository.RepairRequestRepository;
import com.walter.toolkit.security_starter.audit.Auditable;
import com.walter.toolkit.security_starter.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class IntakeInspectionService {

    private final IntakeInspectionRepository intakeInspectionRepository;
    private final BuildOrderRepository buildOrderRepository;
    private final RepairRequestRepository repairRequestRepository;
    private final CloudinaryStorageService cloudinaryStorageService;

    @Transactional
    @Auditable(action = "RECORD_INTAKE_INSPECTION")
    public IntakeInspectionResponse recordIntakeInspection(
            IntakeInspectionRequest request,
            List<MultipartFile> intakePhotos,
            AppUser foreman) {

        if (request.buildOrderId() == null && request.repairRequestId() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "JOB_REQUIRED", "Specify either a Build Order ID or Repair Request ID");
        }
        if (request.buildOrderId() != null && request.repairRequestId() != null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "AMBIGUOUS_JOB", "Inspection must belong to either a Build Order or a Repair Request, not both");
        }

        IntakeInspection inspection = new IntakeInspection();
        String folderRef;

        if (request.buildOrderId() != null) {
            if (intakeInspectionRepository.findByBuildOrderId(request.buildOrderId()).isPresent()) {
                throw new ApiException(HttpStatus.CONFLICT, "INSPECTION_EXISTS", "Intake inspection already recorded for this build order");
            }
            BuildOrder order = buildOrderRepository.findById(request.buildOrderId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Build order not found"));
            inspection.setBuildOrder(order);
            folderRef = "intake/" + order.getOrderNumber();
        } else {
            if (intakeInspectionRepository.findByRepairRequestId(request.repairRequestId()).isPresent()) {
                throw new ApiException(HttpStatus.CONFLICT, "INSPECTION_EXISTS", "Intake inspection already recorded for this repair request");
            }
            RepairRequest repair = repairRequestRepository.findById(request.repairRequestId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REPAIR_NOT_FOUND", "Repair request not found"));
            inspection.setRepairRequest(repair);
            folderRef = "intake/" + repair.getRepairNumber();
        }

        List<String> photoUrls = cloudinaryStorageService.uploadMultipleFiles(intakePhotos, folderRef);

        inspection.setInspectedBy(foreman);
        inspection.setOdometerReading(request.odometerReading());
        inspection.setFuelLevel(request.fuelLevel());
        inspection.setExistingDamagesNotes(request.existingDamagesNotes());
        inspection.setAccessoriesInCab(request.accessoriesInCab());
        inspection.setIntakePhotoUrls(photoUrls);

        return mapToResponse(intakeInspectionRepository.save(inspection));
    }

    @Transactional(readOnly = true)
    public IntakeInspectionResponse getByBuildOrderId(UUID buildOrderId, AppUser currentUser) {
        IntakeInspection inspection = intakeInspectionRepository.findByBuildOrderId(buildOrderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INSPECTION_NOT_FOUND", "No intake inspection found for this build order"));

        if (currentUser.getRoles().contains("CLIENT") && !inspection.getBuildOrder().getClient().getId().equals(currentUser.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "You are not authorized to view this intake inspection");
        }
        return mapToResponse(inspection);
    }

    @Transactional(readOnly = true)
    public IntakeInspectionResponse getByRepairRequestId(UUID repairRequestId, AppUser currentUser) {
        IntakeInspection inspection = intakeInspectionRepository.findByRepairRequestId(repairRequestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INSPECTION_NOT_FOUND", "No intake inspection found for this repair request"));

        if (currentUser.getRoles().contains("CLIENT") && !inspection.getRepairRequest().getClient().getId().equals(currentUser.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "You are not authorized to view this intake inspection");
        }
        return mapToResponse(inspection);
    }

    public IntakeInspectionResponse mapToResponse(IntakeInspection i) {
        return new IntakeInspectionResponse(
                i.getId(),
                i.getBuildOrder() != null ? i.getBuildOrder().getId() : null,
                i.getRepairRequest() != null ? i.getRepairRequest().getId() : null,
                i.getOdometerReading(),
                i.getFuelLevel(),
                i.getExistingDamagesNotes(),
                i.getAccessoriesInCab(),
                List.copyOf(i.getIntakePhotoUrls()),
                i.getInspectedBy().getFullName(),
                i.getInspectedAt()
        );
    }
}
