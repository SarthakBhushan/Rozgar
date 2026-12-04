package com.rozgar.backend.catalog.dto.response;

import com.rozgar.backend.common.response.PagedResponse;

import java.util.List;

public record CatalogSearchResponse(
        String query,
        List<String> expandedKeywords,
        boolean aiEnhanced,
        PagedResponse<CatalogItemResponse> items
) {
}
