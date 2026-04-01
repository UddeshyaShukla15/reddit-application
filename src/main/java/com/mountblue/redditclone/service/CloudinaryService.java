package com.mountblue.redditclone.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@Service
public class CloudinaryService {

    @Autowired
    private Cloudinary cloudinary;
    public String uploadFile(MultipartFile file) {
        try {
            String contentType = file.getContentType();

            Map<String, Object> options;

            if (contentType != null && contentType.startsWith("video")) {
                options = ObjectUtils.asMap(
                        "resource_type", "video"
                );
            } else {
                options = ObjectUtils.emptyMap();
            }

            Map uploadResult = cloudinary.uploader().upload(
                    file.getInputStream(),
                    options
            );

            return uploadResult.get("secure_url").toString();

        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException("File upload failed");
        }
    }
}

