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

    @Schema(description = "Tên mô hình", example = "Unified Hybrid Content-Based TF-IDF + SPMF Mining Model")
    private String modelName;

    @Schema(description = "Tổng số sản phẩm đang hoạt động đã được vector hóa", example = "2963")
    private int indexedProducts;

    @Schema(description = "Tổng số sản phẩm còn tồn kho sẵn sàng gợi ý", example = "469")
    private int inStockProducts;

    @Schema(description = "Kích thước tập đặc trưng TF-IDF (terms + structured specs)", example = "11621")
    private int vocabularySize;

    @Schema(description = "Số cặp sản phẩm có tín hiệu mua kèm đang nạp (từ SPMF mining_association_rules hoặc đơn thật)", example = "0")
    private int coPurchasePairs;

    @Schema(description = "Số sản phẩm đã được gắn nhãn phân cụm từ SPMF Product Clustering", example = "2831")
    private int activeProductClusters;

    @Schema(description = "Số luật kết hợp SPMF đang được pha trộn vào mô hình gợi ý", example = "0")
    private int activeMiningRules;

    @Schema(description = "Nguồn luật SPMF đang kích hoạt (NONE | REAL | DEMO_BENCHMARK)", example = "NONE")
    private String miningRuleOrigin;

    @Schema(description = "Trọng số pha trộn thích nghi alpha cho luật SPMF (0.0 khi ở chế độ Catalog-First)", example = "0.0")
    private double adaptiveMiningAlpha;

    @Schema(description = "Có đang tách bỏ đơn hàng seed demo khỏi luồng gợi ý hay không", example = "true")
    private boolean excludeSeedOrders;

    @Schema(description = "Số khách hàng đã có tín hiệu tương tác", example = "12")
    private int warmUsers;

    @Schema(description = "Thời điểm huấn luyện / cập nhật chỉ mục gần nhất")
    private Instant lastBuiltAt;

    @Schema(description = "Thời gian xây dựng chỉ mục mô hình (ms)", example = "1259")
    private long buildTimeMs;
}
