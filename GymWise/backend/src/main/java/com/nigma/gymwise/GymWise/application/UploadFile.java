package com.nigma.gymwise.GymWise.application;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

@Service
public class UploadFile {

    private final Cloudinary cloudinary;
    private final String IMG_DEFAULT = "default.jpg"; // You can place a default image URL here if needed

    public UploadFile(Cloudinary cloudinary) {
        this.cloudinary = cloudinary;
    }

    public String upload(MultipartFile multipartFile) throws IOException {
        if (multipartFile == null || multipartFile.isEmpty()) {
            return IMG_DEFAULT; // Or a placeholder URL from Cloudinary
        }

        // Upload the file to Cloudinary
        Map uploadResult = cloudinary.uploader().upload(multipartFile.getBytes(), ObjectUtils.emptyMap());
        
        // Return the secure URL provided by Cloudinary
        return uploadResult.get("secure_url").toString();
    }

    public void delete(String imageUrl) {
        if (imageUrl == null || imageUrl.equals(IMG_DEFAULT) || imageUrl.isEmpty()) {
            return;
        }

        try {
            // Extract the public ID from the URL
            // Example URL: https://res.cloudinary.com/demo/image/upload/v1570979139/sample.jpg
            // The public ID here is "sample"
            String publicId = extractPublicId(imageUrl);
            
            if (publicId != null) {
                cloudinary.uploader().destroy(publicId, ObjectUtils.emptyMap());
            }
        } catch (Exception e) {
            System.err.println("Error deleting image from Cloudinary: " + e.getMessage());
        }
    }

    private String extractPublicId(String imageUrl) {
        try {
            int lastSlashIndex = imageUrl.lastIndexOf('/');
            int lastDotIndex = imageUrl.lastIndexOf('.');
            
            if (lastSlashIndex != -1 && lastDotIndex != -1 && lastDotIndex > lastSlashIndex) {
                return imageUrl.substring(lastSlashIndex + 1, lastDotIndex);
            }
        } catch (Exception e) {
            // Handle parsing errors silently
        }
        return null;
    }

    public String uploadVideo(MultipartFile multipartFile) throws IOException {
        if (multipartFile == null || multipartFile.isEmpty()) {
            return null; // No default video
        }

        Map uploadResult = cloudinary.uploader().upload(multipartFile.getBytes(), ObjectUtils.asMap("resource_type", "video"));
        return uploadResult.get("secure_url").toString();
    }

    public void deleteVideo(String videoUrl) {
        if (videoUrl == null || videoUrl.isEmpty()) {
            return;
        }
        try {
            String publicId = extractPublicId(videoUrl);
            if (publicId != null) {
                cloudinary.uploader().destroy(publicId, ObjectUtils.asMap("resource_type", "video"));
            }
        } catch (Exception e) {
            System.err.println("Error deleting video from Cloudinary: " + e.getMessage());
        }
    }
}
