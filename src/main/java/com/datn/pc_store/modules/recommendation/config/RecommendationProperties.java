package com.datn.pc_store.modules.recommendation.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.recommendation")
public class RecommendationProperties {
    /**
     * Khi true (mặc định): bỏ qua các đơn hàng seed demo (id <= app.mining.demo-seed-max-order-id)
     * để hệ thống gợi ý chỉ sử dụng 100% dữ liệu Catalog thật + tương tác thật mới phát sinh.
     */
    private boolean excludeSeedOrders = true;

    /**
     * Khi false (mặc định): chỉ pha trộn luật kết hợp SPMF từ phiên chạy data_origin = REAL.
     * Bật true nếu muốn demo khả năng pha trộn luật SPMF từ tập benchmark V3.
     */
    private boolean useDemoMiningRules = false;
}
