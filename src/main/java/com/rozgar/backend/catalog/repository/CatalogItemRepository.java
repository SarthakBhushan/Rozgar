package com.rozgar.backend.catalog.repository;

import com.rozgar.backend.catalog.entity.CatalogItem;
import com.rozgar.backend.catalog.enums.CatalogItemStatus;
import com.rozgar.backend.catalog.enums.CatalogItemType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface CatalogItemRepository extends JpaRepository<CatalogItem, Long> {

    Page<CatalogItem> findByBusinessId(Long businessId, Pageable pageable);

    Page<CatalogItem> findByBusinessIdAndStatus(
            Long businessId, CatalogItemStatus status, Pageable pageable);

    long countByBusinessIdAndStatus(Long businessId, CatalogItemStatus status);

    long countByCategoryIdAndStatus(Long categoryId, CatalogItemStatus status);

    // Unified browse: categoryId and/or type are optional. Powers homepage + full browse.
    @Query("""
        SELECT c FROM CatalogItem c
        WHERE c.status = :status
          AND (:categoryId IS NULL OR c.category.id = :categoryId)
          AND (:type IS NULL OR c.itemType = :type)
        ORDER BY c.createdAt DESC
        """)
    Page<CatalogItem> browse(
            @Param("status") CatalogItemStatus status,
            @Param("categoryId") Long categoryId,
            @Param("type") CatalogItemType type,
            Pageable pageable);
}