package com.JomeTech.jometech.service;

import com.JomeTech.jometech.dto.request.CreateRepairRequest;
import com.JomeTech.jometech.enums.OrderStatus;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.model.RepairRequest;
import com.JomeTech.jometech.repository.RepairRequestRepository;
import com.walter.toolkit.security_starter.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RepairRequestService {

    private final RepairRequestRepository repairRequestRepository;
    private final CloudinaryStorageService cloudinaryStorageService;
    private static final SecureRandom RANDOM = new SecureRandom();

    @Transactional
    public RepairRequest submitRepairRequest(CreateRepairRequest request, List<MultipartFile>damagePhotos, AppUser client){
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
        repair.setStatus(OrderStatus.QUOTED);

        return repairRequestRepository.save(repair);
    }
    private String generateUniqueRepairNumber(){
        String datePart = LocalDate.now().format(DateTimeFormatter.ISO_DATE);
        String candidate;
        do{
            candidate = "JOM-REP-" + datePart + "-" + String.format("%04d",RANDOM.nextInt(10000));
        }while(repairRequestRepository.existsByRepairNumber(candidate));
        return candidate;
    }
}
