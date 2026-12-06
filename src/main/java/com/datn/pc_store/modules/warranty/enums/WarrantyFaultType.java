package com.datn.pc_store.modules.warranty.enums;

import com.datn.pc_store.common.exception.BadRequestException;
import com.fasterxml.jackson.annotation.JsonCreator;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Phân loại lỗi giám định bảo hành: MANUFACTURER (Lỗi nhà sản xuất), USER (Lỗi người dùng), OTHER (Nguyên nhân khác)")
public enum WarrantyFaultType {
    MANUFACTURER,
    USER,
    OTHER;

    @JsonCreator
    public static WarrantyFaultType fromJson(Object input) {
        if (input == null) {
            return null;
        }
        String raw = input.toString().trim();
        if (raw.isEmpty()) {
            return null;
        }
        String upper = raw.toUpperCase();
        return switch (upper) {
            case "MANUFACTURER", "0" -> MANUFACTURER;
            case "USER", "USER_DAMAGE", "1" -> USER;
            case "OTHER", "SOFTWARE", "2" -> OTHER;
            default -> throw new BadRequestException("Loại lỗi giám định không hợp lệ: " + raw);
        };
    }
}
