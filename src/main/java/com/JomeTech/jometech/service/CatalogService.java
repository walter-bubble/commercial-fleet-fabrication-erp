package com.JomeTech.jometech.service;

import com.JomeTech.jometech.dto.request.CreateAddonRequest;
import com.JomeTech.jometech.dto.request.CreateBodyTypeRequest;
import com.JomeTech.jometech.dto.request.CreateChassisModelRequest;
import com.JomeTech.jometech.dto.request.CreateReadyMadeBodyRequest;
import com.JomeTech.jometech.dto.response.AddonOptionResponse;
import com.JomeTech.jometech.dto.response.BodyTypeResponse;
import com.JomeTech.jometech.dto.response.ChassisModelResponse;
import com.JomeTech.jometech.dto.response.ReadyMadeBodyResponse;
import com.JomeTech.jometech.enums.ReadyMadeBodyStatus;
import com.JomeTech.jometech.model.AddonOption;
import com.JomeTech.jometech.model.BodyType;
import com.JomeTech.jometech.model.ChassisModel;
import com.JomeTech.jometech.model.ReadyMadeBody;
import com.JomeTech.jometech.repository.AddonOptionRepository;
import com.JomeTech.jometech.repository.BodyTypeRepository;
import com.JomeTech.jometech.repository.ChassisModelRepository;
import com.JomeTech.jometech.repository.ReadyMadeBodyRepository;
import com.walter.toolkit.security_starter.audit.Auditable;
import com.walter.toolkit.security_starter.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CatalogService {

    private final ChassisModelRepository chassisModelRepository;
    private final BodyTypeRepository bodyTypeRepository;
    private final ReadyMadeBodyRepository readyMadeBodyRepository;
    private final AddonOptionRepository addonOptionRepository;
    private final CloudinaryStorageService cloudinaryStorageService;

    @Transactional(readOnly = true)
    public List<ChassisModelResponse> getActiveChassisModels() {
        return chassisModelRepository.findByActiveTrueOrderByCreatedAtAsc()
                .stream()
                .map(this::toChassisResponse)
                .toList();
    }

    @Transactional
    @Auditable(action = "CREATE_CHASSIS_MODEL")
    public ChassisModelResponse createChassisModel(CreateChassisModelRequest request) {
        if (chassisModelRepository.existsByModelNameIgnoreCase(request.modelName().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "MODEL_EXISTS", "Chassis model already exists");
        }
        ChassisModel model = new ChassisModel();
        model.setManufacturer(request.manufacturer().trim());
        model.setModelName(request.modelName().trim());
        model.setTonnageCapacity(request.tonnageCapacity());
        return toChassisResponse(chassisModelRepository.save(model));
    }

    @Transactional(readOnly = true)
    public List<BodyTypeResponse> getActiveBodyTypes() {
        return bodyTypeRepository.findByActiveTrueOrderByCreatedAtAsc()
                .stream()
                .map(this::toBodyTypeResponse)
                .toList();
    }

    @Transactional
    @Auditable(action = "CREATE_BODY_TYPE")
    public BodyTypeResponse createBodyType(CreateBodyTypeRequest request, List<MultipartFile> photos) {
        if (bodyTypeRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "BODY_TYPE_EXISTS", "Body type already exists");
        }
        BodyType bodyType = new BodyType();
        bodyType.setName(request.name().trim());
        bodyType.setDescription(request.description());
        bodyType.setBasePrice(request.basePrice());
        bodyType.setSamplePhotosUrls(cloudinaryStorageService.uploadMultipleFiles(photos, "body-types"));
        return toBodyTypeResponse(bodyTypeRepository.saveAndFlush(bodyType));
    }

    @Transactional(readOnly = true)
    public List<ReadyMadeBodyResponse> getAvailableReadyMadeBodies() {
        return readyMadeBodyRepository.findByStatusOrderByCreatedAtDesc(ReadyMadeBodyStatus.AVAILABLE)
                .stream()
                .map(this::toReadyMadeResponse)
                .toList();
    }

    @Transactional
    @Auditable(action = "CREATE_READY_MADE_BODY")
    public ReadyMadeBodyResponse createReadyMadeBody(CreateReadyMadeBodyRequest request, List<MultipartFile> photos) {
        BodyType bodyType = bodyTypeRepository.findById(request.bodyTypeId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BODY_TYPE_NOT_FOUND", "Body type not found"));

        ReadyMadeBody readyBody = new ReadyMadeBody();
        readyBody.setTitle(request.title().trim());
        readyBody.setBodyType(bodyType);
        readyBody.setCompatibleChassis(request.compatibleChassis().trim());
        readyBody.setDimensions(request.dimensions().trim());
        readyBody.setSteelGauge(request.steelGauge());
        readyBody.setCurrentColor(request.currentColor());
        readyBody.setPrice(request.price());
        readyBody.setPhotoUrls(cloudinaryStorageService.uploadMultipleFiles(photos, "ready-made"));
        return toReadyMadeResponse(readyMadeBodyRepository.save(readyBody));
    }

    @Transactional(readOnly = true)
    public List<AddonOptionResponse> getActiveAddons() {
        return addonOptionRepository.findByActiveTrue()
                .stream()
                .map(this::toAddonResponse)
                .toList();
    }

    @Transactional
    @Auditable(action = "CREATE_ADDON_OPTION")
    public AddonOptionResponse createAddon(CreateAddonRequest request) {
        if (addonOptionRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "ADDON_EXISTS", "Add-on option already exists");
        }
        AddonOption addon = new AddonOption();
        addon.setName(request.name().trim());
        addon.setDescription(request.description());
        addon.setUnitPrice(request.unitPrice());
        return toAddonResponse(addonOptionRepository.save(addon));
    }

    private ChassisModelResponse toChassisResponse(ChassisModel c) {
        return new ChassisModelResponse(c.getId(), c.getManufacturer(), c.getModelName(), c.getTonnageCapacity(), c.isActive(), c.getCreatedAt());
    }

    private BodyTypeResponse toBodyTypeResponse(BodyType b) {
        return new BodyTypeResponse(b.getId(), b.getName(), b.getDescription(), b.getBasePrice(), List.copyOf(b.getSamplePhotosUrls()), b.isActive(), b.getCreatedAt());
    }

    private ReadyMadeBodyResponse toReadyMadeResponse(ReadyMadeBody r) {
        return new ReadyMadeBodyResponse(
                r.getId(), r.getTitle(), r.getBodyType().getId(), r.getBodyType().getName(),
                r.getCompatibleChassis(), r.getDimensions(), r.getSteelGauge(), r.getCurrentColor(),
                r.getPrice(), r.getStatus().name(), List.copyOf(r.getPhotoUrls()), r.getCreatedAt()
        );
    }

    private AddonOptionResponse toAddonResponse(AddonOption a) {
        return new AddonOptionResponse(a.getId(), a.getName(), a.getDescription(), a.getUnitPrice(), a.isActive());
    }
}
