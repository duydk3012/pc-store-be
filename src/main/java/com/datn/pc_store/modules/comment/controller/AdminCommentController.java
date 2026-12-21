package com.datn.pc_store.modules.comment.controller;

import com.datn.pc_store.common.dto.PageResponse;
import com.datn.pc_store.modules.comment.dto.CommentResponse;
import com.datn.pc_store.modules.comment.service.CommentService;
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
@RequestMapping("/api/admin/comments")
@Tag(name = "Product comments (Admin)")
public class AdminCommentController {
    private final CommentService service;

    @GetMapping
    @Operation(summary = "Danh sách bình luận gốc toàn hệ thống có phân trang cho Admin/Staff")
    public PageResponse<CommentResponse> listAll(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size
    ) {
        return service.listAllAdmin(productId, keyword, page, size);
    }
}
