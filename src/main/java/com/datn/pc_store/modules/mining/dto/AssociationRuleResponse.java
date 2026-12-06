package com.datn.pc_store.modules.mining.dto;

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
@Schema(description = "Luật kết hợp giỏ hàng khai phá bằng SPMF FP-Growth + Agrawal94")
public class AssociationRuleResponse {
    private Long id;
    private Long runId;
    private List<ItemRef> antecedents;
    private List<ItemRef> consequents;
    private double support;
    private double confidence;
    private double lift;
    private int occurrenceCount;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ItemRef {
        private Long id;
        private String name;
        private String code;
    }
}
