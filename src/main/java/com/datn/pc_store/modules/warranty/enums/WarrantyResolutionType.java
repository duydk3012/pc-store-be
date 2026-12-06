package com.datn.pc_store.modules.warranty.enums;

import com.datn.pc_store.common.exception.BadRequestException;
import com.fasterxml.jackson.annotation.JsonCreator;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Phương án xử lý bảo hành: REPAIR (Sửa chữa), PART_REPLACEMENT (Thay thế linh kiện), EXCHANGE_1_1 (Đổi mới 1:1)")
public enum WarrantyResolutionType {
    REPAIR,
    PART_REPLACEMENT,
    EXCHANGE_1_1;

    @JsonCreator
    public static WarrantyResolutionType fromJson(Object input) {
        if (input == null) {
            return null;
        }
        String raw = input.toString().trim();
        if (raw.isEmpty()) {
            return null;
        }
        String upper = raw.toUpperCase();
        return switch (upper) {
            case "REPAIR", "REPAIRED", "0" -> REPAIR;
            case "PART_REPLACEMENT", "PARTS_REPLACED", "1" -> PART_REPLACEMENT;
            case "EXCHANGE_1_1", "NEW_EXCHANGE", "2" -> EXCHANGE_1_1;
            default -> throw new BadRequestException("Phương án xử lý bảo hành không hợp lệ: " + raw);
        };
    }
}
