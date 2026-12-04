package com.rozgar.backend.business.controller;

import com.rozgar.backend.auth.repository.UserRepository;
import com.rozgar.backend.business.enums.BusinessStatus;
import com.rozgar.backend.business.repository.BusinessRepository;
import com.rozgar.backend.catalog.enums.CatalogItemStatus;
import com.rozgar.backend.catalog.repository.CatalogItemRepository;
import com.rozgar.backend.common.response.ApiResponse;
import com.rozgar.backend.rfq.enums.RfqStatus;
import com.rozgar.backend.rfq.repository.RfqRepository;
import com.rozgar.backend.transactions.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/analytics")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminAnalyticsController {

    private final UserRepository userRepository;
    private final BusinessRepository businessRepository;
    private final CatalogItemRepository catalogItemRepository;
    private final RfqRepository rfqRepository;
    private final OrderRepository orderRepository;

    @GetMapping
    public ResponseEntity<ApiResponse<AdminAnalyticsResponse>> getAnalytics() {
        AdminAnalyticsResponse stats = new AdminAnalyticsResponse(
                userRepository.count(),
                businessRepository.count(),
                businessRepository.countByStatus(BusinessStatus.PENDING),
                businessRepository.countByStatus(BusinessStatus.VERIFIED),
                businessRepository.countByStatus(BusinessStatus.REJECTED),
                catalogItemRepository.count(),
                catalogItemRepository.countByStatus(CatalogItemStatus.ACTIVE),
                rfqRepository.count(),
                rfqRepository.countByStatus(RfqStatus.OPEN),
                orderRepository.count()
        );
        return ResponseEntity.ok(ApiResponse.success(stats));
    }

    public record AdminAnalyticsResponse(
            long totalUsers,
            long totalBusinesses,
            long pendingBusinesses,
            long verifiedBusinesses,
            long rejectedBusinesses,
            long totalCatalogItems,
            long activeCatalogItems,
            long totalRfqs,
            long openRfqs,
            long totalOrders
    ) {
    }
}
