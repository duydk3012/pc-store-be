package com.datn.pc_store.modules.mining.event;

import com.datn.pc_store.modules.mining.enums.MiningModelType;

/**
 * Sự kiện phát ra khi một phiên chạy Data Mining được kích hoạt làm active,
 * giúp RecommendationService tự động làm mới chỉ mục in-memory mà không tạo phụ thuộc vòng.
 */
public record MiningModelActivatedEvent(Long runId, MiningModelType modelType) {
}
