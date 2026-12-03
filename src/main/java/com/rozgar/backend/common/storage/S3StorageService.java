package com.rozgar.backend.common.storage;

import com.rozgar.backend.common.exception.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.util.UUID;

@Slf4j
@Service
public class S3StorageService implements StorageService {


    private final S3Client s3Client;

    @Value("${rozgar.storage.bucket}")
    private String bucket;

    @Value("${rozgar.storage.public-url-base}")
    private String publicUrlBase;

    public S3StorageService(S3Client s3Client) {
        this.s3Client = s3Client;
    }

    @Override
    public String upload(MultipartFile file, String keyPrefix) {
        String key = keyPrefix + "/" + UUID.randomUUID() + extractExtension(file.getOriginalFilename());

        try {
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(bucket)
                            .key(key)
                            .contentType(file.getContentType())
                            .build(),
                    RequestBody.fromInputStream(file.getInputStream(), file.getSize())
            );
        } catch (IOException e) {
            log.error("Failed to read file for S3 upload", e);
            throw new BadRequestException("Failed to read uploaded file.");
        } catch (software.amazon.awssdk.services.s3.model.S3Exception e) {
            log.error("S3 error uploading to bucket '{}': {}", bucket, e.getMessage(), e);
            throw new RuntimeException("Storage service unavailable. Please try again later.");
        }

        String base = publicUrlBase.endsWith("/") ? publicUrlBase : publicUrlBase + "/";
        return base + key;
    }

    private String extractExtension(String filename) {
        if (filename == null || !filename.contains(".")) return "";
        return filename.substring(filename.lastIndexOf('.'));
    }
}