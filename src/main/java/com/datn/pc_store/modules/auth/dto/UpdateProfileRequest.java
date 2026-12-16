package com.datn.pc_store.modules.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "Yêu cầu cập nhật thông tin cá nhân của tài khoản đang đăng nhập")
public record UpdateProfileRequest(
        @Schema(description = "Họ và tên", example = "Nguyễn Văn A")
        @Size(max = 100, message = "Họ và tên không được vượt quá 100 ký tự")
        String fullName,

        @Schema(description = "Số điện thoại", example = "0987654321")
        @Size(max = 15, message = "Số điện thoại không được vượt quá 15 ký tự")
        String phoneNumber,

        @Schema(description = "Địa chỉ", example = "123 Cầu Giấy, Hà Nội")
        @Size(max = 500, message = "Địa chỉ không được vượt quá 500 ký tự")
        String address
) {
}
