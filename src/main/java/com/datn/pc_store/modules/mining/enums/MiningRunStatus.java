package com.datn.pc_store.modules.mining.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum MiningRunStatus {
    RUNNING(0),
    SUCCESS(1),
    FAILED(2),
    SKIPPED_INSUFFICIENT_DATA(3);

    private final int code;

    public static MiningRunStatus fromCode(int code) {
        for (MiningRunStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("Invalid MiningRunStatus code: " + code);
    }
}
