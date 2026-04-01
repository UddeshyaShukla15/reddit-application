//package com.mountblue.redditclone.service;
//
//import com.cloudinary.Cloudinary;
//import com.cloudinary.utils.ObjectUtils;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.stereotype.Service;
//import org.springframework.web.multipart.MultipartFile;
//
//import java.util.Map;
//
//@Service
//public class CloudinaryService {
//
//    @Autowired
//    private Cloudinary cloudinary;
//    public String uploadFile(MultipartFile file) {
//        try {
//            String contentType = file.getContentType();
//
//            Map<String, Object> options;
//
//            if (contentType != null && contentType.startsWith("video")) {
//                options = ObjectUtils.asMap(
//                        "resource_type", "video"
//                );
//            } else {
//                options = ObjectUtils.emptyMap();
//            }
//
//            Map uploadResult = cloudinary.uploader().upload(
//                    file.getInputStream(),
//                    options
//            );
//
//            return uploadResult.get("secure_url").toString();
//
//        } catch (Exception e) {
//            e.printStackTrace();
//            throw new RuntimeException("File upload failed");
//        }
//    }
//}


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

    public String uploadFile(MultipartFile file, String folderName) {

        try {
            String contentType = file.getContentType();

            if (contentType == null) {
                throw new RuntimeException("Invalid file type");
            }

            Map<String, Object> options;

            if (contentType.startsWith("image")) {

                options = ObjectUtils.asMap(
                        "folder", "reddit_clone/" + folderName,
                        "resource_type", "image",

                        "transformation", new Object[]{

                                ObjectUtils.asMap(
                                        "width", 800,
                                        "height", 800,
                                        "crop", "limit"
                                ),

                                ObjectUtils.asMap(
                                        "quality", "auto:good"
                                ),

                                ObjectUtils.asMap(
                                        "fetch_format", "auto"
                                )
                        }
                );
            }

            else if (contentType.startsWith("video")) {

                options = ObjectUtils.asMap(
                        "folder", "reddit_clone/" + folderName,
                        "resource_type", "video",

                        "transformation", new Object[]{

                                ObjectUtils.asMap(
                                        "width", 720,
                                        "height", 1280,
                                        "crop", "limit"
                                ),

                                ObjectUtils.asMap(
                                        "quality", "auto"
                                ),

                                ObjectUtils.asMap(
                                        "bit_rate", "500k"
                                )
                        }
                );
            }

            else {
                throw new RuntimeException("Only image and video allowed");
            }

            Map uploadResult = cloudinary.uploader().upload(
                    file.getBytes(),
                    options
            );

            return uploadResult.get("secure_url").toString();

        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException("Upload failed: " + e.getMessage());
        }
    }
}