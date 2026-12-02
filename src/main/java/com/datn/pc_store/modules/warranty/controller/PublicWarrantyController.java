package com.datn.pc_store.modules.warranty.controller;

import com.datn.pc_store.common.dto.PageResponse;
import com.datn.pc_store.common.util.SecurityUtils;
import com.datn.pc_store.modules.warranty.dto.CustomerMyWarrantyResponse;
import com.datn.pc_store.modules.warranty.dto.CustomerWarrantyLookupResponse;
import com.datn.pc_store.modules.warranty.service.CustomerWarrantyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/warranties")
@RequiredArgsConstructor
@Tag(name = "Warranties (Customer & Public)", description = "API tra cứu bảo hành theo serial sản phẩm và xem danh sách bảo hành dành cho khách hàng")
public class PublicWarrantyController {

    private final CustomerWarrantyService customerWarrantyService;

    @GetMapping("/lookup/{serialNumber}")
    @SecurityRequirements
    @Operation(summary = "Tra cứu bảo hành công khai theo số serial (Path)",
            description = "Không yêu cầu đăng nhập. Hỗ trợ tra cứu cả serial gốc lúc mua hàng và serial thay thế trong quá trình bảo hành. Thông tin cá nhân của khách hàng được che mờ.")
    public ResponseEntity<CustomerWarrantyLookupResponse> lookupByPath(
            @Parameter(description = "Số serial sản phẩm", example = "SN-AMZ-MB-0441-001")
            @PathVariable String serialNumber
    ) {
        return ResponseEntity.ok(customerWarrantyService.lookupBySerialNumber(serialNumber));
    }

    @GetMapping("/lookup")
    @SecurityRequirements
    @Operation(summary = "Tra cứu bảo hành công khai theo số serial (Query param)",
            description = "Không yêu cầu đăng nhập. Truyền serialNumber qua query param để hỗ trợ trường hợp mã serial có ký tự đặc biệt.")
    public ResponseEntity<CustomerWarrantyLookupResponse> lookupByParam(
            @Parameter(description = "Số serial sản phẩm", example = "SN-AMZ-MB-0441-001")
            @RequestParam String serialNumber
    ) {
        return ResponseEntity.ok(customerWarrantyService.lookupBySerialNumber(serialNumber));
    }

    @GetMapping("/by-serial/{serialNumber}")
    @SecurityRequirements
    @Operation(summary = "Tra cứu bảo hành công khai theo số serial (Alias)",
            description = "Đường dẫn tương thích để tra cứu bảo hành công khai theo số serial sản phẩm.")
    public ResponseEntity<CustomerWarrantyLookupResponse> lookupBySerialAlias(
            @Parameter(description = "Số serial sản phẩm", example = "SN-AMZ-MB-0441-001")
            @PathVariable String serialNumber
    ) {
        return ResponseEntity.ok(customerWarrantyService.lookupBySerialNumber(serialNumber));
    }

    @GetMapping("/my")
    @Operation(summary = "Danh sách bảo hành của khách hàng đang đăng nhập",
            description = "Yêu cầu tài khoản ROLE_CUSTOMER. Trả về tất cả gói bảo hành thuộc các đơn hàng đã hoàn tất của tài khoản hiện tại.")
    public ResponseEntity<PageResponse<CustomerMyWarrantyResponse>> getMyWarranties(
            @Parameter(description = "Từ khóa tìm kiếm theo serial, mã sản phẩm, tên sản phẩm, mã đơn hoặc tên chính sách")
            @RequestParam(required = false) String keyword,
            @Parameter(description = "Lọc theo trạng thái: ALL, ACTIVE, EXPIRING_SOON, EXPIRED, VOIDED")
            @RequestParam(required = false) String status,
            @ParameterObject @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        Long customerId = SecurityUtils.requireCurrentUser().getId();
        return ResponseEntity.ok(customerWarrantyService.getMyWarranties(customerId, keyword, status, pageable));
    }
}
