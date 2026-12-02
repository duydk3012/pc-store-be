package com.datn.pc_store.modules.recommendation.dto;

import com.datn.pc_store.modules.product.enums.ProductType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Sản phẩm được đề xuất bởi hệ thống gợi ý kèm điểm số và lý do")
public class RecommendedProductResponse {

    @Schema(description = "ID sản phẩm", example = "30001")
    private Long id;

    @Schema(description = "Tên sản phẩm", example = "Laptop Lenovo Legion Slim 7")
    private String name;

    @Schema(description = "Mã sản phẩm", example = "LAP-0001")
    private String code;

    @Schema(description = "Slug sản phẩm", example = "laptop-lenovo-legion-slim-7")
    private String slug;

    @Schema(description = "Giá bán hiện tại (VNĐ)", example = "39660000")
    private Long price;

    @Schema(description = "Đường dẫn ảnh sản phẩm")
    private String imageUrl;

    @Schema(description = "ID thương hiệu", example = "10008")
    private Long brandId;

    @Schema(description = "Tên thương hiệu", example = "Lenovo")
    private String brandName;

    @Schema(description = "ID danh mục chính", example = "30007")
    private Long primaryCategoryId;

    @Schema(description = "Tên danh mục chính", example = "Laptop Gaming")
    private String primaryCategoryName;

    @Schema(description = "Loại sản phẩm", example = "OTHER")
    private ProductType productType;

    @Schema(description = "Số lượng tồn kho khả dụng", example = "5")
    private Integer availableStock;

    @Schema(description = "Điểm đánh giá trung bình (0..5)", example = "4.67")
    private Double averageRating;

    @Schema(description = "Tổng số lượt đánh giá", example = "6")
    private Integer reviewCount;

    @Schema(description = "Tổng số lượng đã bán thành công", example = "12")
    private Integer soldCount;

    @Schema(description = "Điểm phù hợp từ mô hình gợi ý (0.0 -> 1.0)", example = "0.8421")
    private Double score;

    @Schema(description = "Chiến lược gợi ý áp dụng", example = "CONTENT_SIMILARITY")
    private String strategy;

    @Schema(description = "Lý do gợi ý hiển thị cho người dùng", example = "Tương đồng cấu hình & phân khúc giá")
    private String reason;
}
