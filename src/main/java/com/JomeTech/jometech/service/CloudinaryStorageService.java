package com.JomeTech.jometech.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.walter.toolkit.security_starter.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CloudinaryStorageService {

    private final Cloudinary cloudinary;

    public String uploadFile(MultipartFile file,String folder){
        if(file==null || file.isEmpty()){
            throw new ApiException(HttpStatus.BAD_REQUEST,"UPLOAD_CAN'T_BE_EMPTY","Uploaded file cannot be empty");
        }
        try{
            Map<?,?>uploadResult = cloudinary.uploader().upload(
                    file.getBytes(),
                    ObjectUtils.asMap(
                            "folder","jometech/" + folder,
                            "resource_type","auto"
                    )
            );
            return uploadResult.get("secure_url").toString();
        }catch (IOException e){
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,"FAILED_TO_UPLOAD","Failed to upload file to cloudinary");
        }
    }
    public List<String> uploadMultipleFiles(List<MultipartFile>files,String folder){
        List<String>urls = new ArrayList<>();
        if(files==null || files.isEmpty()){
            return urls;
        }
        for(MultipartFile file:files){
            if(urls.isEmpty()){
                urls.add(uploadFile(file,folder));
            }
        }
        return urls;
    }
}