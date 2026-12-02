package com.datn.pc_store.modules.warranty.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Thông tin bảo hành sản phẩm thuộc đơn hàng của khách hàng đang đăng nhập")
public record CustomerMyWarrantyResponse(
        Long warrantyId,
        Long orderId,
        String orderCode,
        Instant purchaseDate,
        String serialNumber,
        String currentSerialNumber,
        Long productId,
        String productName,
        String productCode,
        String productImageUrl,
        String brandName,
        String categoryName,
        Long policyId,
        String policyName,
        int durationDays,
        Instant startDate,
        Instant endDate,
        boolean active,
        String status,
        long remainingDays,
        long requestsCount
) {}
