package com.rozgar.backend.catalog.dto.response;

import com.rozgar.backend.business.entity.Business;
import com.rozgar.backend.catalog.entity.CatalogItem;
import com.rozgar.backend.catalog.enums.CatalogItemStatus;
import com.rozgar.backend.catalog.enums.CatalogItemType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CatalogItemResponse(

        Long id,
        String name,
        String description,
        CatalogItemType itemType,
        CategoryResponse category,      // null if no category assigned
        BigDecimal pricePerUnit,
        String unit,
        Integer minOrderQuantity,
        Long businessId,
        String businessName,            // null if business wasn't resolved by caller
        String businessCity,
        String imageUrl,                // null until seller uploads one
        CatalogItemStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static CatalogItemResponse from(CatalogItem item) {
        return from(item, null);
    }

    public static CatalogItemResponse from(CatalogItem item, Business business) {
        return from(item, business, item.getImageUrl());
    }

    public static CatalogItemResponse from(CatalogItem item, Business business, String resolvedImageUrl) {
        return new CatalogItemResponse(
                item.getId(),
                item.getName(),
                item.getDescription(),
                item.getItemType(),
                item.getCategory() != null
                        ? CategoryResponse.from(item.getCategory()) : null,
                item.getPricePerUnit(),
                item.getUnit(),
                item.getMinOrderQuantity(),
                item.getBusinessId(),
                business != null ? business.getName() : null,
                business != null ? business.getCity() : null,
                resolvedImageUrl,
                item.getStatus(),
                item.getCreatedAt(),
                item.getUpdatedAt()
        );
    }
}
