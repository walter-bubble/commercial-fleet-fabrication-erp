package com.JomeTech.jometech.controller;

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
import com.JomeTech.jometech.service.CatalogService;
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

    private final CatalogService catalogService;

    @GetMapping("/chassis-models")
    public ResponseEntity<ApiResponse<List<ChassisModelResponse>>> getChassisModels() {
        return ResponseEntity.ok(ApiResponse.success("Active chassis models", catalogService.getActiveChassisModels()));
    }

    @PostMapping("/chassis-models")
    @PreAuthorize("hasAnyRole('SALES_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ChassisModelResponse>> createChassisModel(@Valid @RequestBody CreateChassisModelRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Chassis model created", catalogService.createChassisModel(request)));
    }

    @GetMapping("/body-types")
    public ResponseEntity<ApiResponse<List<BodyTypeResponse>>> getBodyTypes() {
        return ResponseEntity.ok(ApiResponse.success("Active body types", catalogService.getActiveBodyTypes()));
    }

    @PostMapping(value = "/body-types", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SALES_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BodyTypeResponse>> createBodyType(
            @Valid @RequestPart("data") CreateBodyTypeRequest request,
            @RequestPart(value = "photos", required = false) List<MultipartFile> photos) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Body type created", catalogService.createBodyType(request, photos)));
    }

    @GetMapping("/ready-made-bodies")
    public ResponseEntity<ApiResponse<List<ReadyMadeBodyResponse>>> getAvailableReadyMadeBodies() {
        return ResponseEntity.ok(ApiResponse.success("Available ready-made bodies", catalogService.getAvailableReadyMadeBodies()));
    }

    @PostMapping(value = "/ready-made-bodies", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SALES_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReadyMadeBodyResponse>> createReadyMadeBody(
            @Valid @RequestPart("data") CreateReadyMadeBodyRequest request,
            @RequestPart(value = "photos", required = false) List<MultipartFile> photos) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Ready-made body added to stock", catalogService.createReadyMadeBody(request, photos)));
    }

    @GetMapping("/addons")
    public ResponseEntity<ApiResponse<List<AddonOptionResponse>>> getAddons() {
        return ResponseEntity.ok(ApiResponse.success("Active add-on options", catalogService.getActiveAddons()));
    }

    @PostMapping("/addons")
    @PreAuthorize("hasAnyRole('SALES_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<AddonOptionResponse>> createAddon(@Valid @RequestBody CreateAddonRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Add-on created", catalogService.createAddon(request)));
    }
}
