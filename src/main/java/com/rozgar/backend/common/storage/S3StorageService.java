package com.rozgar.backend.common.storage;

import com.rozgar.backend.common.exception.BadRequestException;
import com.rozgar.backend.common.exception.RozgarException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
public class S3StorageService implements StorageService {

    private static final Duration PRESIGN_DURATION = Duration.ofHours(24);

    private static final Map<String, String> CONTENT_TYPE_EXTENSIONS = Map.of(
            "image/jpeg", ".jpg",
            "image/jpg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp",
            "image/gif", ".gif",
            "image/svg+xml", ".svg",
            "image/avif", ".avif"
    );

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;

    @Value("${rozgar.storage.bucket}")
    private String bucket;

    @Value("${rozgar.storage.public-url-base}")
    private String publicUrlBase;

    public S3StorageService(S3Client s3Client, S3Presigner s3Presigner) {
        this.s3Client = s3Client;
        this.s3Presigner = s3Presigner;
    }

    @Override
    public String upload(MultipartFile file, String keyPrefix) {
        String key = keyPrefix + "/" + UUID.randomUUID() + resolveExtension(file);

        try (InputStream inputStream = file.getInputStream()) {
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(bucket)
                            .key(key)
                            .contentType(file.getContentType())
                            .build(),
                    RequestBody.fromInputStream(inputStream, file.getSize())
            );
        } catch (IOException e) {
            log.error("Failed to read file for S3 upload", e);
            throw new BadRequestException("Failed to read uploaded file.");
        } catch (SdkException e) {
            log.error("S3 error uploading to bucket '{}': {}", bucket, e.getMessage(), e);
            throw new RozgarException(
                    "Storage service unavailable. Please try again later.",
                    "STORAGE_UNAVAILABLE",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }

        String base = publicUrlBase.endsWith("/") ? publicUrlBase : publicUrlBase + "/";
        return base + key;
    }

    @Override
    public String resolveUrl(String storedValue) {
        if (storedValue == null || storedValue.isBlank()) {
            return null;
        }
        String key = extractObjectKey(storedValue);
        if (key == null) {
            return storedValue;
        }
        try {
            GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                    .signatureDuration(PRESIGN_DURATION)
                    .getObjectRequest(GetObjectRequest.builder()
                            .bucket(bucket)
                            .key(key)
                            .build())
                    .build();
            return s3Presigner.presignGetObject(presignRequest).url().toString();
        } catch (SdkException e) {
            log.warn("Failed to presign S3 URL for key '{}': {}", key, e.getMessage());
            return storedValue;
        }
    }

    private String extractObjectKey(String storedValue) {
        if (publicUrlBase != null && !publicUrlBase.isBlank()) {
            String base = publicUrlBase.endsWith("/") ? publicUrlBase : publicUrlBase + "/";
            if (storedValue.startsWith(base)) {
                return storedValue.substring(base.length());
            }
        }
        String bucketSegment = "/" + bucket + "/";
        int bucketIdx = storedValue.indexOf(bucketSegment);
        if (bucketIdx >= 0) {
            return storedValue.substring(bucketIdx + bucketSegment.length());
        }
        if (!storedValue.startsWith("http://") && !storedValue.startsWith("https://")) {
            return storedValue.startsWith("/") ? storedValue.substring(1) : storedValue;
        }
        return null;
    }

    private String resolveExtension(MultipartFile file) {
        String filename = file.getOriginalFilename();
        if (filename != null) {
            int lastDot = filename.lastIndexOf('.');
            if (lastDot >= 0 && lastDot < filename.length() - 1) {
                String ext = filename.substring(lastDot).toLowerCase();
                if (ext.matches("\\.[a-z0-9]{1,10}")) {
                    return ext;
                }
            }
        }
        String contentType = file.getContentType();
        if (contentType != null) {
            return CONTENT_TYPE_EXTENSIONS.getOrDefault(contentType.toLowerCase(), "");
        }
        return "";
    }
}