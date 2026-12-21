package com.datn.pc_store.modules.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Thông tin tài khoản đang đăng nhập")
public record CurrentUserResponse(
        @Schema(description = "ID tài khoản", example = "1")
        Long id,
        @Schema(description = "Tên đăng nhập", example = "customer01")
        String username,
        @Schema(description = "Danh sách quyền của tài khoản", example = "[\"ROLE_CUSTOMER\"]")
        List<String> authorities,
        boolean emailVerified,
        @Schema(description = "Họ và tên", example = "Nguyễn Văn A")
        String fullName,
        @Schema(description = "Địa chỉ email", example = "customer01@example.com")
        String email,
        @Schema(description = "Số điện thoại", example = "0901234567")
        String phoneNumber,
        @Schema(description = "Địa chỉ", example = "Hà Nội")
        String address
) {
    public CurrentUserResponse(Long id, String username, List<String> authorities, boolean emailVerified) {
        this(id, username, authorities, emailVerified, null, null, null, null);
    }
}
