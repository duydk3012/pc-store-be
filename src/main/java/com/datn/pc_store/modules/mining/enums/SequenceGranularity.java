package com.datn.pc_store.modules.mining.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum SequenceGranularity {
    PRODUCT(0),
    CATEGORY(1);

    private final int code;

    public static SequenceGranularity fromCode(int code) {
        for (SequenceGranularity g : values()) {
            if (g.code == code) {
                return g;
            }
        }
        throw new IllegalArgumentException("Invalid SequenceGranularity code: " + code);
    }
}
