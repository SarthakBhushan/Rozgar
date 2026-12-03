package com.rozgar.backend.common.storage;

import org.springframework.web.multipart.MultipartFile;

public interface StorageService {
    /**
     * Uploads a file under the given key prefix and returns a publicly accessible URL.
     */
    String upload(MultipartFile file, String keyPrefix);
}