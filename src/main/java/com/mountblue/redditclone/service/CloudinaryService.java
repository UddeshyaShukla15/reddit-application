////package com.mountblue.redditclone.service;
////
////import com.cloudinary.Cloudinary;
////import com.cloudinary.utils.ObjectUtils;
////import org.springframework.beans.factory.annotation.Autowired;
////import org.springframework.stereotype.Service;
////import org.springframework.web.multipart.MultipartFile;
////
////import java.util.Map;
////
////@Service
////public class CloudinaryService {
////
////    @Autowired
////    private Cloudinary cloudinary;
////    public String uploadFile(MultipartFile file) {
////        try {
////            String contentType = file.getContentType();
////
////            Map<String, Object> options;
////
////            if (contentType != null && contentType.startsWith("video")) {
////                options = ObjectUtils.asMap(
////                        "resource_type", "video"
////                );
////            } else {
////                options = ObjectUtils.emptyMap();
////            }
////
////            Map uploadResult = cloudinary.uploader().upload(
////                    file.getInputStream(),
////                    options
////            );
////
////            return uploadResult.get("secure_url").toString();
////
////        } catch (Exception e) {
////            e.printStackTrace();
////            throw new RuntimeException("File upload failed");
////        }
////    }
////}
//
//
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
//
//    public String uploadFile(MultipartFile file, String folderName) {
//
//        try {
//            String contentType = file.getContentType();
//
//            if (contentType == null) {
//                throw new RuntimeException("Invalid file type");
//            }
//
//            Map<String, Object> options;
//
//            if (contentType.startsWith("image")) {
//
//                options = ObjectUtils.asMap(
//                        "folder", "reddit_clone/" + folderName,
//                        "resource_type", "image",
//
//                        "transformation", java.util.Arrays.asList(
//
//                                ObjectUtils.asMap(
//                                        "width", 500,
//                                        "height", 800,
//                                        "crop", "limit"
//                                ),
//
//                                ObjectUtils.asMap(
//                                        "quality", "auto:good"
//                                ),
//
//                                ObjectUtils.asMap(
//                                        "fetch_format", "auto"
//                                )
//                        )
//                );
//            }
//
//            else if (contentType.startsWith("video")) {
//
//                options = ObjectUtils.asMap(
//                        "folder", "reddit_clone/" + folderName,
//                        "resource_type", "video",
//
//                        "transformation", new Object[]{
//
//                                ObjectUtils.asMap(
//                                        "width", 720,
//                                        "height", 1280,
//                                        "crop", "limit"
//                                ),
//
//                                ObjectUtils.asMap(
//                                        "quality", "auto"
//                                ),
//
//                                ObjectUtils.asMap(
//                                        "bit_rate", "500k"
//                                )
//                        }
//                );
//            }
//
//            else {
//                throw new RuntimeException("Only image and video allowed");
//            }
//
//            Map uploadResult = cloudinary.uploader().upload(
//                    file.getBytes(),
//                    options
//            );
//
//            return uploadResult.get("secure_url").toString();
//
//        } catch (Exception e) {
//            e.printStackTrace();
//            throw new RuntimeException("Upload failed: " + e.getMessage());
//        }
//    }
//}

package com.mountblue.redditclone.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;

@Service
public class CloudinaryService {

    private final Cloudinary cloudinary;

    public CloudinaryService(Cloudinary cloudinary) {
        this.cloudinary = cloudinary;
    }

    private static final int MAX_WIDTH = 792;
    private static final int MAX_HEIGHT = 500;
    private static final long MAX_IMAGE_SIZE = 20L * 1024 * 1024;
    private static final long MAX_VIDEO_SIZE = 50L * 1024 * 1024;

    public String uploadFile(MultipartFile file) {

        try {
            String contentType = file.getContentType();
            long fileSize = file.getSize();

            Map uploadResult;

            if (contentType != null && contentType.startsWith("image/")) {

                validateImage(fileSize);

                byte[] imageData;

                if ("image/svg+xml".equalsIgnoreCase(contentType)) {
                    imageData = file.getBytes();
                } else {
                    imageData = resizeImage(file);
                }

                uploadResult = cloudinary.uploader().upload(
                        imageData,
                        ObjectUtils.asMap(
                                "resource_type", "image",
                                "format", "webp",
                                "quality", "auto:best"
                        )
                );

            } else if (contentType != null && contentType.startsWith("video/")) {

                validateVideo(fileSize);

                uploadResult = cloudinary.uploader().upload(
                        file.getBytes(),
                        ObjectUtils.asMap(
                                "resource_type", "video"
                        )
                );

            } else {
                throw new RuntimeException("Unsupported file type");
            }

            return uploadResult.get("secure_url").toString();

        } catch (IOException e) {
            throw new RuntimeException("File upload failed", e);
        }
    }

    private byte[] resizeImage(MultipartFile file) throws IOException {

        BufferedImage originalImage = ImageIO.read(file.getInputStream());

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        Thumbnails.of(originalImage)
                .size(MAX_WIDTH, MAX_HEIGHT)
                .outputFormat("jpg")
                .toOutputStream(outputStream);

        return outputStream.toByteArray();
    }

    private void validateImage(long fileSize) {
        if (fileSize > MAX_IMAGE_SIZE) {
            throw new RuntimeException("Image size exceeds 20MB");
        }
    }

    private void validateVideo(long fileSize) {
        if (fileSize > MAX_VIDEO_SIZE) {
            throw new RuntimeException("Video size exceeds 50MB");
        }
    }
}