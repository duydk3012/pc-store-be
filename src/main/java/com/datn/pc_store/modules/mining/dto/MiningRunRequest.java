package com.datn.pc_store.modules.mining.dto;

import com.datn.pc_store.modules.mining.enums.MiningDataOrigin;
import com.datn.pc_store.modules.mining.enums.MiningModelType;
import com.datn.pc_store.modules.mining.enums.SequenceGranularity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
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
@Schema(description = "Yêu cầu thực thi một thuật toán khai phá dữ liệu SPMF")
public class MiningRunRequest {

    @NotNull(message = "Loại mô hình khai phá (modelType) là bắt buộc")
    @Schema(description = "Loại bài toán khai phá", example = "PRODUCT_CLUSTERING")
    private MiningModelType modelType;

    @Schema(description = "Nguồn dữ liệu: REAL (mặc định, an toàn Production) hoặc DEMO_BENCHMARK (kiểm chứng trên tập đơn V3). Riêng PRODUCT_CLUSTERING luôn dùng REAL.", example = "REAL")
    @Builder.Default
    private MiningDataOrigin dataOrigin = MiningDataOrigin.REAL;

    @Schema(description = "Ngưỡng độ hỗ trợ tối thiểu cho FP-Growth / PrefixSpan (0 < minSupport <= 1)", example = "0.025")
    private Double minSupport;

    @Schema(description = "Ngưỡng độ tin cậy tối thiểu cho Association Rules (0 < minConfidence <= 1)", example = "0.30")
    private Double minConfidence;

    @Schema(description = "Ngưỡng hệ số nâng tối thiểu cho Association Rules (minLift >= 0.5)", example = "1.2")
    private Double minLift;

    @Schema(description = "Số cụm K cho K-Means (2..10, mặc định 4)", example = "4")
    private Integer k;

    @Schema(description = "Độ chi tiết chuỗi cho PrefixSpan: CATEGORY (mặc định) hoặc PRODUCT", example = "CATEGORY")
    private SequenceGranularity granularity;

    @Schema(description = "Tự động kích hoạt (is_active = 1) nếu chạy thành công", example = "true")
    @Builder.Default
    private Boolean activateOnSuccess = true;
}
