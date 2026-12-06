package com.datn.pc_store.modules.mining.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum MiningModelType {
    ASSOCIATION_RULE(0),
    SEQUENTIAL_PATTERN(1),
    RFM_CLUSTERING(2),
    PRODUCT_CLUSTERING(3);

    private final int code;

    public static MiningModelType fromCode(int code) {
        for (MiningModelType t : values()) {
            if (t.code == code) {
                return t;
            }
        }
        throw new IllegalArgumentException("Invalid MiningModelType code: " + code);
    }
}
