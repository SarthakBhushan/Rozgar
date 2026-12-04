package com.rozgar.backend.common.storage;

import org.springframework.web.multipart.MultipartFile;

public interface StorageService {
    /**
     * Uploads a file under the given key prefix and returns a stored URL/key.
     */
    String upload(MultipartFile file, String keyPrefix);

    /**
     * Resolves a stored URL/key into a browser-accessible URL (e.g. a presigned GET URL for private buckets).
     */
    String resolveUrl(String storedValue);
}