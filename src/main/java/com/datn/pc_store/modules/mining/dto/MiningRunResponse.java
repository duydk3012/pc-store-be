package com.datn.pc_store.modules.mining.dto;

import com.datn.pc_store.modules.mining.enums.MiningDataOrigin;
import com.datn.pc_store.modules.mining.enums.MiningModelType;
import com.datn.pc_store.modules.mining.enums.MiningRunStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Thông tin một phiên chạy thuật toán khai phá dữ liệu SPMF")
public class MiningRunResponse {
    private Long id;
    private MiningModelType modelType;
    private String algorithmName;
    private MiningDataOrigin dataOrigin;
    private Map<String, Object> parameters;
    private Map<String, Object> metrics;
    private int recordCount;
    private MiningRunStatus status;
    private boolean active;
    private String note;
    private Instant startedAt;
    private Instant finishedAt;
    private Long createdBy;
}
