package com.JomeTech.jometech.controller;

import com.JomeTech.jometech.dto.request.CreateAddonRequest;
import com.JomeTech.jometech.dto.request.CreateBodyTypeRequest;
import com.JomeTech.jometech.dto.request.CreateChassisModelRequest;
import com.JomeTech.jometech.dto.request.CreateReadyMadeBodyRequest;
import com.JomeTech.jometech.enums.ReadyMadeBodyStatus;
import com.JomeTech.jometech.model.AddonOption;
import com.JomeTech.jometech.model.BodyType;
import com.JomeTech.jometech.model.ChassisModel;
import com.JomeTech.jometech.model.ReadyMadeBody;
import com.JomeTech.jometech.repository.AddonOptionRepository;
import com.JomeTech.jometech.repository.BodyTypeRepository;
import com.JomeTech.jometech.repository.ChassisModelRepository;
import com.JomeTech.jometech.repository.ReadyMadeBodyRepository;
import com.JomeTech.jometech.service.CloudinaryStorageService;
import com.walter.toolkit.security_starter.exception.ApiException;
import com.walter.toolkit.security_starter.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/catalog")
@RequiredArgsConstructor
public class CatalogController {

    private final ChassisModelRepository chassisModelRepository;
    private final BodyTypeRepository bodyTypeRepository;
    private final ReadyMadeBodyRepository readyMadeBodyRepository;
    private final AddonOptionRepository addonOptionRepository;
    private final CloudinaryStorageService cloudinaryStorageService;

    @GetMapping("/chassis-models")
    public ResponseEntity<ApiResponse<List<ChassisModel>>> getChassisModels() {
        return ResponseEntity.ok(ApiResponse.success(
                "Active chassis models", chassisModelRepository.findByActiveTrueOrderByCreatedAtAsc()));
    }

    @PostMapping("/chassis-models")
    @PreAuthorize("hasAnyRole('SALES_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ChassisModel>> createChassisModel(@Valid @RequestBody CreateChassisModelRequest request) {
        if (chassisModelRepository.existsByModelNameIgnoreCase(request.modelName().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "MODEL_EXISTS", "Chassis model already exists");
        }
        ChassisModel model = new ChassisModel();
        model.setManufacturer(request.manufacturer().trim());
        model.setModelName(request.modelName().trim());
        model.setTonnageCapacity(request.tonnageCapacity());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Chassis model created", chassisModelRepository.save(model)));
    }

    @GetMapping("/body-types")
    public ResponseEntity<ApiResponse<List<BodyType>>> getBodyTypes() {
        return ResponseEntity.ok(ApiResponse.success(
                "Active body types",
                bodyTypeRepository.findByActiveTrueOrderByCreatedAtAsc()
        ));
    }

    @PostMapping(value = "/body-types", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SALES_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BodyType>> createBodyType(
            @Valid @RequestPart("data") CreateBodyTypeRequest request,
            @RequestPart(value = "photos", required = false) List<MultipartFile> photos) {

        if (bodyTypeRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "BODY_TYPE_EXISTS", "Body type already exists");
        }
        BodyType bodyType = new BodyType();
        bodyType.setName(request.name().trim());
        bodyType.setDescription(request.description());
        bodyType.setBasePrice(request.basePrice());
        bodyType.setSamplePhotosUrls(cloudinaryStorageService.uploadMultipleFiles(photos, "body-types"));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Body type created", bodyTypeRepository.save(bodyType)));
    }

    @GetMapping("/ready-made-bodies")
    public ResponseEntity<ApiResponse<List<ReadyMadeBody>>> getAvailableReadyMadeBodies() {
        return ResponseEntity.ok(ApiResponse.success(
                "Available ready-made bodies",
                readyMadeBodyRepository.findByStatusOrderByCreatedAtDesc(ReadyMadeBodyStatus.AVAILABLE)
        ));
    }

    @PostMapping(value = "/ready-made-bodies", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SALES_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReadyMadeBody>> createReadyMadeBody(
            @Valid @RequestPart("data") CreateReadyMadeBodyRequest request,
            @RequestPart(value = "photos", required = false) List<MultipartFile> photos) {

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

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Ready-made body added to stock", readyMadeBodyRepository.save(readyBody)));
    }

    @GetMapping("/addons")
    public ResponseEntity<ApiResponse<List<AddonOption>>> getAddons() {
        return ResponseEntity.ok(ApiResponse.success("Active add-on options", addonOptionRepository.findByActiveTrue()));
    }

    @PostMapping("/addons")
    @PreAuthorize("hasAnyRole('SALES_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<AddonOption>> createAddon(@Valid @RequestBody CreateAddonRequest request) {
        AddonOption addon = new AddonOption();
        addon.setName(request.name().trim());
        addon.setDescription(request.description());
        addon.setUnitPrice(request.unitPrice());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Add-on created", addonOptionRepository.save(addon)));
    }
}
