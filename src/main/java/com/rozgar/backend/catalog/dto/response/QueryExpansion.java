package com.rozgar.backend.catalog.dto.response;

import java.util.List;

public record QueryExpansion(
        List<String> keywords,
        String suggestedType,
        boolean aiEnhanced
) {
}
