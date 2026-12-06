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
        @Schema(description = "Trạng thái bảo hành", allowableValues = {"ACTIVE", "EXPIRING_SOON", "EXPIRED", "VOIDED", "NO_WARRANTY"})
        String status,
        long remainingDays,
        int totalRequests,
        List<PolicyItem> policies,
        List<TimelineItem> timeline,
        @Schema(description = "True nếu serial tra cứu là serial lỗi đã bị thu hồi qua đổi mới 1:1")
        boolean retiredByExchange,
        @Schema(description = "Số serial mới nhất đang kế thừa hiệu lực bảo hành hiện tại")
        String currentActiveSerialNumber
) {
    public CustomerWarrantyLookupResponse(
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
        this(
                serialNumber, replacementSerial, originalSerialNumber, replacedInRequestCode,
                productId, productName, productCode, productImageUrl, brandName, categoryName,
                maskedOrderCode, maskedCustomerName, maskedCustomerPhone, purchaseDate,
                warrantyStartDate, warrantyEndDate, policyName, durationDays, active, status,
                remainingDays, totalRequests, policies, timeline, false, serialNumber
        );
    }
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
