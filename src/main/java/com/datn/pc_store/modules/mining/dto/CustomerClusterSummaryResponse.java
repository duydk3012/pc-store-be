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
@Schema(description = "Tổng hợp phân cụm khách hàng RFM bằng SPMF AlgoKMeans")
public class CustomerClusterSummaryResponse {
    private Long runId;
    private MiningDataOrigin dataOrigin;
    private Instant finishedAt;
    private int totalCustomers;
    private double globalSilhouetteScore;
    private List<CustomerClusterGroup> clusters;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CustomerClusterGroup {
        private int clusterId;
        private String clusterLabel;
        private int customerCount;
        private long totalRevenueVnd;
        private double avgRecencyDays;
        private double avgFrequency;
        private long avgMonetaryVnd;
        private double avgSilhouette;
        private List<CustomerClusterMember> members;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CustomerClusterMember {
        private Long userId;
        private String username;
        private String fullName;
        private int recencyDays;
        private int frequency;
        private long monetaryVnd;
        private double silhouetteSample;
    }
}
