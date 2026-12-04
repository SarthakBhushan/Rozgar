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

import java.math.BigDecimal;

@Repository
public interface CatalogItemRepository extends JpaRepository<CatalogItem, Long> {

    Page<CatalogItem> findByBusinessId(Long businessId, Pageable pageable);

    Page<CatalogItem> findByBusinessIdAndStatus(
            Long businessId, CatalogItemStatus status, Pageable pageable);

    long countByBusinessIdAndStatus(Long businessId, CatalogItemStatus status);

    long countByCategoryIdAndStatus(Long categoryId, CatalogItemStatus status);

    long countByStatus(CatalogItemStatus status);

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

    @Query(value = """
        SELECT c.*
        FROM catalog_items c
        JOIN businesses b ON b.id = c.business_id
        LEFT JOIN categories cat ON cat.id = c.category_id
        WHERE c.status = 'ACTIVE'
          AND (CAST(:type AS VARCHAR) IS NULL OR c.item_type = CAST(:type AS VARCHAR))
          AND (CAST(:categoryId AS BIGINT) IS NULL OR c.category_id = CAST(:categoryId AS BIGINT))
          AND (CAST(:city AS VARCHAR) IS NULL OR lower(b.city) LIKE '%' || lower(CAST(:city AS VARCHAR)) || '%')
          AND (CAST(:minPrice AS NUMERIC) IS NULL OR c.price_per_unit >= CAST(:minPrice AS NUMERIC))
          AND (CAST(:maxPrice AS NUMERIC) IS NULL OR c.price_per_unit <= CAST(:maxPrice AS NUMERIC))
          AND (
              to_tsvector('english', coalesce(c.name, '') || ' ' || coalesce(c.description, '') || ' ' || coalesce(cat.name, ''))
                  @@ websearch_to_tsquery('english', :rawQuery)
              OR (
                  :expandedTsQuery <> ''
                  AND to_tsvector('english', coalesce(c.name, '') || ' ' || coalesce(c.description, '') || ' ' || coalesce(cat.name, ''))
                      @@ to_tsquery('english', :expandedTsQuery)
              )
              OR similarity(lower(c.name), lower(:rawQuery)) > 0.2
              OR lower(c.name) LIKE '%' || lower(:rawQuery) || '%'
          )
        ORDER BY (
            CASE
                WHEN lower(c.name) = lower(:rawQuery) THEN 120.0
                WHEN lower(c.name) LIKE lower(:rawQuery) || '%' THEN 90.0
                WHEN lower(c.name) LIKE '%' || lower(:rawQuery) || '%' THEN 60.0
                ELSE 0.0
            END
            + 40.0 * ts_rank(
                to_tsvector('english', coalesce(c.name, '') || ' ' || coalesce(c.description, '') || ' ' || coalesce(cat.name, '')),
                websearch_to_tsquery('english', :rawQuery)
            )
            + 25.0 * similarity(lower(c.name), lower(:rawQuery))
            + CASE
                WHEN :expandedTsQuery <> '' THEN
                    15.0 * ts_rank(
                        to_tsvector('english', coalesce(c.name, '') || ' ' || coalesce(c.description, '') || ' ' || coalesce(cat.name, '')),
                        to_tsquery('english', :expandedTsQuery)
                    )
                ELSE 0.0
            END
        ) DESC, c.created_at DESC
        """,
        countQuery = """
        SELECT count(*)
        FROM catalog_items c
        JOIN businesses b ON b.id = c.business_id
        LEFT JOIN categories cat ON cat.id = c.category_id
        WHERE c.status = 'ACTIVE'
          AND (CAST(:type AS VARCHAR) IS NULL OR c.item_type = CAST(:type AS VARCHAR))
          AND (CAST(:categoryId AS BIGINT) IS NULL OR c.category_id = CAST(:categoryId AS BIGINT))
          AND (CAST(:city AS VARCHAR) IS NULL OR lower(b.city) LIKE '%' || lower(CAST(:city AS VARCHAR)) || '%')
          AND (CAST(:minPrice AS NUMERIC) IS NULL OR c.price_per_unit >= CAST(:minPrice AS NUMERIC))
          AND (CAST(:maxPrice AS NUMERIC) IS NULL OR c.price_per_unit <= CAST(:maxPrice AS NUMERIC))
          AND (
              to_tsvector('english', coalesce(c.name, '') || ' ' || coalesce(c.description, '') || ' ' || coalesce(cat.name, ''))
                  @@ websearch_to_tsquery('english', :rawQuery)
              OR (
                  :expandedTsQuery <> ''
                  AND to_tsvector('english', coalesce(c.name, '') || ' ' || coalesce(c.description, '') || ' ' || coalesce(cat.name, ''))
                      @@ to_tsquery('english', :expandedTsQuery)
              )
              OR similarity(lower(c.name), lower(:rawQuery)) > 0.2
              OR lower(c.name) LIKE '%' || lower(:rawQuery) || '%'
          )
        """,
        nativeQuery = true)
    Page<CatalogItem> hybridSearch(
            @Param("rawQuery") String rawQuery,
            @Param("expandedTsQuery") String expandedTsQuery,
            @Param("type") String type,
            @Param("categoryId") Long categoryId,
            @Param("city") String city,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            Pageable pageable);
}