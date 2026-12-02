package com.datn.pc_store.modules.recommendation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Thông tin trạng thái mô hình Recommendation đang chạy trong bộ nhớ")
public class RecommendationModelInfoResponse {

    @Schema(description = "Tên mô hình", example = "Hybrid Content-Based TF-IDF + Co-Purchase Cosine Model")
    private String modelName;

    @Schema(description = "Tổng số sản phẩm đang hoạt động đã được vector hóa", example = "469")
    private int indexedProducts;

    @Schema(description = "Tổng số sản phẩm còn tồn kho sẵn sàng gợi ý", example = "469")
    private int inStockProducts;

    @Schema(description = "Kích thước tập đặc trưng TF-IDF (terms + structured specs)", example = "1850")
    private int vocabularySize;

    @Schema(description = "Số cặp sản phẩm có lịch sử mua kèm từ đơn hàng hoàn tất", example = "420")
    private int coPurchasePairs;

    @Schema(description = "Số khách hàng đã có tín hiệu tương tác", example = "29")
    private int warmUsers;

    @Schema(description = "Thời điểm huấn luyện / cập nhật chỉ mục gần nhất")
    private Instant lastBuiltAt;

    @Schema(description = "Thời gian xây dựng chỉ mục mô hình (ms)", example = "18")
    private long buildTimeMs;
}
