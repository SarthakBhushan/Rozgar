package com.rozgar.backend.catalog.service;

import com.rozgar.backend.auth.entity.User;
import com.rozgar.backend.business.entity.Business;
import com.rozgar.backend.business.repository.BusinessRepository;
import com.rozgar.backend.catalog.dto.request.CreateCatalogItemRequest;
import com.rozgar.backend.catalog.dto.request.UpdateCatalogItemRequest;
import com.rozgar.backend.catalog.dto.response.CatalogItemResponse;
import com.rozgar.backend.catalog.dto.response.CatalogSearchResponse;
import com.rozgar.backend.catalog.dto.response.QueryExpansion;
import com.rozgar.backend.catalog.entity.CatalogItem;
import com.rozgar.backend.catalog.entity.Category;
import com.rozgar.backend.catalog.enums.CatalogItemStatus;
import com.rozgar.backend.catalog.enums.CatalogItemType;
import com.rozgar.backend.catalog.repository.CatalogItemRepository;
import com.rozgar.backend.catalog.repository.CategoryRepository;
import com.rozgar.backend.common.exception.BadRequestException;
import com.rozgar.backend.common.exception.ForbiddenException;
import com.rozgar.backend.common.exception.ResourceNotFoundException;
import com.rozgar.backend.common.response.PagedResponse;
import com.rozgar.backend.common.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CatalogService {

    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;

    private final CatalogItemRepository catalogItemRepository;
    private final CategoryRepository categoryRepository;
    private final BusinessRepository businessRepository;
    private final StorageService storageService;
    private final AiQueryExpansionService aiQueryExpansionService;

    @Transactional
    @CacheEvict(value = "catalogItems", allEntries = true)
    public CatalogItemResponse addItem(CreateCatalogItemRequest request, User currentUser) {
        Business business = getOwnedBusiness(currentUser);

        Category category = null;
        if (request.categoryId() != null) {
            category = categoryRepository.findById(request.categoryId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Category", String.valueOf(request.categoryId())));
        }

        CatalogItem item = CatalogItem.builder()
                .name(request.name())
                .description(request.description())
                .itemType(request.itemType())
                .category(category)
                .pricePerUnit(request.pricePerUnit())
                .unit(request.unit())
                .minOrderQuantity(request.minOrderQuantity() != null ? request.minOrderQuantity() : 1)
                .businessId(business.getId())
                .status(CatalogItemStatus.ACTIVE)
                .build();

        return toResponse(catalogItemRepository.save(item), business);
    }

    @Transactional(readOnly = true)
    public CatalogItemResponse getById(Long id) {
        CatalogItem item = findById(id);
        Business business = businessRepository.findById(item.getBusinessId()).orElse(null);
        return toResponse(item, business);
    }

    @Transactional
    @CacheEvict(value = {"catalogItems", "catalogItemDetails"}, allEntries = true)
    public CatalogItemResponse updateItem(Long id, UpdateCatalogItemRequest request, User currentUser) {
        CatalogItem item = findById(id);
        Business business = getOwnedBusiness(currentUser);

        if (!item.getBusinessId().equals(business.getId())) {
            throw new ForbiddenException("This item does not belong to your business.");
        }

        if (request.name()             != null) item.setName(request.name());
        if (request.description()      != null) item.setDescription(request.description());
        if (request.itemType()         != null) item.setItemType(request.itemType());
        if (request.pricePerUnit()     != null) item.setPricePerUnit(request.pricePerUnit());
        if (request.unit()             != null) item.setUnit(request.unit());
        if (request.minOrderQuantity() != null) item.setMinOrderQuantity(request.minOrderQuantity());
        if (request.status()           != null) item.setStatus(request.status());

        if (request.categoryId() != null) {
            Category category = categoryRepository.findById(request.categoryId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Category", String.valueOf(request.categoryId())));
            item.setCategory(category);
        }

        return toResponse(catalogItemRepository.save(item), business);
    }

    @Transactional
    @CacheEvict(value = {"catalogItems", "catalogItemDetails"}, allEntries = true)
    public CatalogItemResponse uploadImage(Long id, MultipartFile file, User currentUser) {
        CatalogItem item = findById(id);
        Business business = getOwnedBusiness(currentUser);

        if (!item.getBusinessId().equals(business.getId())) {
            throw new ForbiddenException("This item does not belong to your business.");
        }
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("File is empty.");
        }
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new BadRequestException("Only image files are allowed.");
        }
        if (file.getSize() > MAX_IMAGE_BYTES) {
            throw new BadRequestException("Image must be under 5MB.");
        }

        String url = storageService.upload(file, "catalog-items/" + id);
        item.setImageUrl(url);
        catalogItemRepository.save(item);

        return toResponse(item, business);
    }

    @Transactional
    @CacheEvict(value = {"catalogItems", "catalogItemDetails"}, allEntries = true)
    public void deleteItem(Long id, User currentUser) {
        CatalogItem item = findById(id);
        Business business = getOwnedBusiness(currentUser);

        if (!item.getBusinessId().equals(business.getId())) {
            throw new ForbiddenException("This item does not belong to your business.");
        }

        catalogItemRepository.delete(item);
    }

    @Transactional(readOnly = true)
    public PagedResponse<CatalogItemResponse> getMyCatalog(User currentUser, int page, int size) {
        Business business = getOwnedBusiness(currentUser);
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return PagedResponse.from(
                catalogItemRepository
                        .findByBusinessId(business.getId(), pageable)
                        .map(item -> toResponse(item, business)));
    }

    @Transactional(readOnly = true)
    public PagedResponse<CatalogItemResponse> getBusinessCatalog(Long businessId, int page, int size) {
        Business business = businessRepository.findById(businessId).orElse(null);
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return PagedResponse.from(
                catalogItemRepository
                        .findByBusinessIdAndStatus(businessId, CatalogItemStatus.ACTIVE, pageable)
                        .map(item -> toResponse(item, business)));
    }

    // Unified browse — categoryId and/or type optional. No params = latest active items (homepage feed).
    @Transactional(readOnly = true)
    public PagedResponse<CatalogItemResponse> browse(Long categoryId, CatalogItemType type, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<CatalogItem> items = catalogItemRepository.browse(CatalogItemStatus.ACTIVE, categoryId, type, pageable);
        return enrichWithBusiness(items);
    }

    @Transactional(readOnly = true)
    public CatalogSearchResponse search(
            String query,
            CatalogItemType type,
            Long categoryId,
            String city,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            int page,
            int size) {
        String trimmedQuery = query == null ? "" : query.trim();
        if (trimmedQuery.isEmpty()) {
            return new CatalogSearchResponse("", List.of(), false, browse(categoryId, type, page, size));
        }

        QueryExpansion expansion = aiQueryExpansionService.expand(trimmedQuery);
        String expandedTsQuery = buildTsQuery(expansion.keywords());
        String typeParam = type != null ? type.name() : null;
        String cityParam = (city != null && !city.isBlank()) ? city.trim() : null;

        Page<CatalogItem> items = catalogItemRepository.hybridSearch(
                trimmedQuery,
                expandedTsQuery,
                typeParam,
                categoryId,
                cityParam,
                minPrice,
                maxPrice,
                PageRequest.of(page, size)
        );

        return new CatalogSearchResponse(
                trimmedQuery,
                expansion.keywords(),
                expansion.aiEnhanced(),
                enrichWithBusiness(items)
        );
    }

    private String buildTsQuery(List<String> keywords) {
        if (keywords == null || keywords.isEmpty()) {
            return "";
        }
        return keywords.stream()
                .map(kw -> Arrays.stream(kw.toLowerCase().split("\\s+"))
                        .map(tok -> tok.replaceAll("[^a-z0-9]", ""))
                        .filter(tok -> tok.length() >= 2)
                        .map(tok -> tok + ":*")
                        .collect(Collectors.joining(" & ")))
                .filter(expr -> !expr.isEmpty())
                .map(expr -> expr.contains("&") ? "(" + expr + ")" : expr)
                .distinct()
                .collect(Collectors.joining(" | "));
    }

    private PagedResponse<CatalogItemResponse> enrichWithBusiness(Page<CatalogItem> items) {
        Set<Long> businessIds = items.getContent().stream()
                .map(CatalogItem::getBusinessId)
                .collect(Collectors.toSet());
        Map<Long, Business> businessMap = businessRepository.findAllById(businessIds).stream()
                .collect(Collectors.toMap(Business::getId, b -> b));
        return PagedResponse.from(
                items.map(item -> toResponse(item, businessMap.get(item.getBusinessId()))));
    }

    private CatalogItemResponse toResponse(CatalogItem item, Business business) {
        return CatalogItemResponse.from(item, business, storageService.resolveUrl(item.getImageUrl()));
    }

    private CatalogItem findById(Long id) {
        return catalogItemRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("CatalogItem", String.valueOf(id)));
    }

    private Business getOwnedBusiness(User currentUser) {
        return businessRepository.findByOwnerId(currentUser.getId())
                .orElseThrow(() -> new BadRequestException(
                        "You must register a business before managing catalog items."));
    }
}