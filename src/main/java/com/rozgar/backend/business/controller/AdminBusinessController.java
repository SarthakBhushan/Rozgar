package com.rozgar.backend.business.controller;

import com.rozgar.backend.business.dto.response.BusinessResponse;
import com.rozgar.backend.business.enums.BusinessStatus;
import com.rozgar.backend.business.service.BusinessService;
import com.rozgar.backend.common.response.ApiResponse;
import com.rozgar.backend.common.response.PagedResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/businesses")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminBusinessController {

    private final BusinessService businessService;

    @GetMapping
    public ResponseEntity<ApiResponse<PagedResponse<BusinessResponse>>> listByStatus(
            @RequestParam(defaultValue = "PENDING") BusinessStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(
                ApiResponse.success(businessService.listByStatus(status, page, size)));
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<ApiResponse<BusinessResponse>> updateStatus(
            @PathVariable Long id,
            @RequestParam BusinessStatus status) {
        return ResponseEntity.ok(
                ApiResponse.success("Business status updated",
                        businessService.updateStatus(id, status)));
    }
}
