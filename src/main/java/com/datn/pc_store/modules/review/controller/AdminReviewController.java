package com.datn.pc_store.modules.review.controller;

import com.datn.pc_store.common.dto.PageResponse;
import com.datn.pc_store.modules.review.dto.ReviewResponse;
import com.datn.pc_store.modules.review.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/reviews")
@Tag(name = "Product reviews (Admin)")
public class AdminReviewController {
    private final ReviewService service;

    @GetMapping
    @Operation(summary = "Danh sách đánh giá sản phẩm toàn hệ thống có phân trang cho Admin/Staff")
    public PageResponse<ReviewResponse> listAll(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) @Min(1) @Max(5) Integer rating,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size
    ) {
        return service.listAllAdmin(productId, rating, keyword, page, size);
    }
}
