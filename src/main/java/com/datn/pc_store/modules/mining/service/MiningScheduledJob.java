package com.datn.pc_store.modules.mining.service;

import com.datn.pc_store.modules.mining.config.MiningProperties;
import com.datn.pc_store.modules.mining.dto.MiningRunRequest;
import com.datn.pc_store.modules.mining.enums.MiningDataOrigin;
import com.datn.pc_store.modules.mining.enums.MiningModelType;
import com.datn.pc_store.modules.mining.enums.SequenceGranularity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Tác vụ định kỳ chạy các pipeline SPMF lúc 02:00 sáng hằng ngày trên dữ liệu REAL.
 * Các pipeline giao dịch sẽ tự động ghi SKIPPED_INSUFFICIENT_DATA nếu chưa đạt ngưỡng đơn hàng thật.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MiningScheduledJob {

    private final MiningOrchestratorService orchestratorService;
    private final MiningProperties miningProperties;

    @Scheduled(cron = "${app.mining.cron:0 0 2 * * *}")
    public void runNightlyRealDataMining() {
        if (!miningProperties.isScheduleEnabled()) {
            return;
        }
        log.info("Bắt đầu tác vụ khai phá dữ liệu SPMF định kỳ (chế độ REAL)...");
        runSafely(MiningRunRequest.builder()
                .modelType(MiningModelType.PRODUCT_CLUSTERING)
                .dataOrigin(MiningDataOrigin.REAL)
                .k(4)
                .activateOnSuccess(true)
                .build());
        runSafely(MiningRunRequest.builder()
                .modelType(MiningModelType.ASSOCIATION_RULE)
                .dataOrigin(MiningDataOrigin.REAL)
                .minSupport(0.025)
                .minConfidence(0.30)
                .minLift(1.2)
                .activateOnSuccess(true)
                .build());
        runSafely(MiningRunRequest.builder()
                .modelType(MiningModelType.SEQUENTIAL_PATTERN)
                .dataOrigin(MiningDataOrigin.REAL)
                .granularity(SequenceGranularity.CATEGORY)
                .minSupport(0.15)
                .activateOnSuccess(true)
                .build());
        runSafely(MiningRunRequest.builder()
                .modelType(MiningModelType.RFM_CLUSTERING)
                .dataOrigin(MiningDataOrigin.REAL)
                .k(4)
                .activateOnSuccess(true)
                .build());
    }

    private void runSafely(MiningRunRequest req) {
        try {
            var res = orchestratorService.runMining(req, null);
            log.info("SPMF Scheduled [{}] -> status={}, records={}", req.getModelType(), res.getStatus(), res.getRecordCount());
        } catch (Exception e) {
            log.warn("SPMF Scheduled [{}] bỏ qua hoặc gặp lỗi: {}", req.getModelType(), e.getMessage());
        }
    }
}
