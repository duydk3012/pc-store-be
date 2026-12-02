package com.datn.pc_store.modules.warranty.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

@Schema(description = "Kết quả tra cứu bảo hành công khai theo số serial sản phẩm cho khách hàng")
public record CustomerWarrantyLookupResponse(
        String serialNumber,
        boolean replacementSerial,
        String originalSerialNumber,
        String replacedInRequestCode,
        Long productId,
        String productName,
        String productCode,
        String productImageUrl,
        String brandName,
        String categoryName,
        String maskedOrderCode,
        String maskedCustomerName,
        String maskedCustomerPhone,
        Instant purchaseDate,
        Instant warrantyStartDate,
        Instant warrantyEndDate,
        String policyName,
        int durationDays,
        boolean active,
        String status,
        long remainingDays,
        int totalRequests,
        List<PolicyItem> policies,
        List<TimelineItem> timeline
) {
    public record PolicyItem(
            Long warrantyId,
            Long policyId,
            String policyName,
            String policyDescription,
            int durationDays,
            Instant startDate,
            Instant endDate,
            boolean active,
            String status,
            long remainingDays
    ) {}

    public record TimelineItem(
            String id,
            Instant timestamp,
            String title,
            String description,
            String actor,
            String type,
            String badgeColor
    ) {}
}
