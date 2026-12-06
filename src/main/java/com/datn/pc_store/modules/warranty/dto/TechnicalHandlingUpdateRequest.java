package com.datn.pc_store.modules.warranty.dto;

import com.datn.pc_store.modules.warranty.enums.WarrantyRequestStatus;

public record TechnicalHandlingUpdateRequest(
        Long technicianId,
        String technicianName,
        String inspectionNotes,
        String faultType,
        String resolutionType,
        String solution,
        Boolean autoCreateExchangePart,
        WarrantyRequestStatus status
) {
    public TechnicalHandlingUpdateRequest(
            Long technicianId,
            String technicianName,
            String inspectionNotes,
            String faultType,
            String solution,
            WarrantyRequestStatus status
    ) {
        this(technicianId, technicianName, inspectionNotes, faultType, null, solution, null, status);
    }
}

