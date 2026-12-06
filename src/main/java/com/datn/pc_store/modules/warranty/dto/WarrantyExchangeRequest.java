package com.datn.pc_store.modules.warranty.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Payload thực hiện đổi mới 1:1 bảo hành tại quầy (1 bước)")
public record WarrantyExchangeRequest(
        Long technicianId,
        String faultType,
        String replacementSerialNumber,
        Long replacementSerialId,
        String inspectionNotes,
        String solution
) {}
