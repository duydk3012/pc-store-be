package com.datn.pc_store.modules.mining.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum MiningDataOrigin {
    REAL(0),
    DEMO_BENCHMARK(1);

    private final int code;

    public static MiningDataOrigin fromCode(int code) {
        for (MiningDataOrigin o : values()) {
            if (o.code == code) {
                return o;
            }
        }
        throw new IllegalArgumentException("Invalid MiningDataOrigin code: " + code);
    }
}
