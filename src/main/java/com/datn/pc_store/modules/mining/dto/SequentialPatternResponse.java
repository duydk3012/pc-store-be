package com.datn.pc_store.modules.mining.dto;

import com.datn.pc_store.modules.mining.enums.SequenceGranularity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Chuỗi hành vi mua nối tiếp khai phá bằng SPMF PrefixSpan")
public class SequentialPatternResponse {
    private Long id;
    private Long runId;
    private SequenceGranularity granularity;
    private List<List<StepItem>> steps;
    private String readableJourney;
    private int supportCount;
    private double supportRatio;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class StepItem {
        private Long id;
        private String name;
    }
}
