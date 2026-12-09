package com.datn.pc_store.modules.mining.dto;

import com.datn.pc_store.modules.mining.enums.MiningDataOrigin;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Tổng hợp kết quả phân cụm sản phẩm thật bằng SPMF AlgoKMeans")
public class ProductClusterSummaryResponse {
    private Long runId;
    private MiningDataOrigin dataOrigin;
    private Instant finishedAt;
    private int totalProducts;
    private double globalSilhouetteScore;
    private List<ProductClusterGroup> clusters;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ProductClusterGroup {
        private int clusterId;
        private String clusterLabel;
        private int productCount;
        private long minPriceVnd;
        private long avgPriceVnd;
        private long maxPriceVnd;
        private double avgSpecScore;
        private double avgSilhouette;
        private List<ProductClusterSample> sampleProducts;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ProductClusterSample {
        private Long productId;
        private String productName;
        private String productCode;
        private String categoryName;
        private Integer clusterId;
        private String clusterLabel;
        private long priceVnd;
        private double specScore;
        private double silhouetteSample;
    }
}
