package com.datn.pc_store.modules.warranty.service;

import com.datn.pc_store.modules.goodsreceipt.entity.ProductSerial;
import com.datn.pc_store.modules.goodsreceipt.enums.ProductSerialStatus;
import com.datn.pc_store.modules.goodsreceipt.repository.ProductSerialRepository;
import com.datn.pc_store.modules.order.entity.OrderItemSerial;
import com.datn.pc_store.modules.order.repository.OrderItemSerialRepository;
import com.datn.pc_store.modules.systemlog.dto.SystemLogCreateCommand;
import com.datn.pc_store.modules.systemlog.enums.SystemLogAction;
import com.datn.pc_store.modules.systemlog.enums.SystemLogModule;
import com.datn.pc_store.modules.systemlog.event.SystemLogPublisher;
import com.datn.pc_store.modules.warranty.entity.Warranty;
import com.datn.pc_store.modules.warranty.entity.WarrantyRequest;
import com.datn.pc_store.modules.warranty.enums.WarrantyRequestStatus;
import com.datn.pc_store.modules.warranty.repository.WarrantyRepository;
import com.datn.pc_store.modules.warranty.repository.WarrantyRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WarrantyTerminationService {

    private final WarrantyRepository warrantyRepository;
    private final WarrantyRequestRepository warrantyRequestRepository;
    private final OrderItemSerialRepository orderItemSerialRepository;
    private final ProductSerialRepository productSerialRepository;
    private final SystemLogPublisher systemLogPublisher;

    public static boolean isReturnedAndTerminated(ProductSerial ps) {
        return ps != null
                && ps.isTerminated()
                && ps.getStatus() == ProductSerialStatus.RETURNED;
    }

    /**
     * Khi serial sản phẩm đã hoàn trả NCC (RETURNED) và có isTerminated = true:
     * - Chuyển trạng thái warranty (status = false) sang inactive nếu không còn serial kế thừa đổi 1:1 đang hoạt động.
     * - Nếu đã đổi 1:1 sang serial mới và serial kế thừa đó vẫn chưa hoàn trả NCC / chưa terminated,
     *   giữ nguyên warranty.status = true để serial kế thừa vẫn bảo hành bình thường;
     *   trạng thái inactive của serial cũ sẽ được đánh dấu riêng theo serial khi tra cứu.
     */
    @Transactional
    public void deactivateWarrantiesForReturnedSerials(Collection<ProductSerial> returnedSerials) {
        if (returnedSerials == null || returnedSerials.isEmpty()) {
            return;
        }

        List<ProductSerial> terminatedReturned = returnedSerials.stream()
                .filter(ps -> ps != null && ps.getId() != null && isReturnedAndTerminated(ps))
                .toList();
        if (terminatedReturned.isEmpty()) {
            return;
        }

        Map<Long, ProductSerial> batchById = terminatedReturned.stream()
                .collect(Collectors.toMap(ProductSerial::getId, Function.identity(), (a, b) -> a));

        Map<Long, ProductSerial> triggerSerialByOisId = new LinkedHashMap<>();

        for (ProductSerial ps : terminatedReturned) {
            List<OrderItemSerial> directLinks = orderItemSerialRepository.findAllByProductSerialId(ps.getId());
            if (directLinks != null) {
                for (OrderItemSerial ois : directLinks) {
                    if (ois.getId() != null) {
                        triggerSerialByOisId.putIfAbsent(ois.getId(), ps);
                    }
                }
            }

            List<WarrantyRequest> replacementReqs = warrantyRequestRepository
                    .findByReplacementSerialIdAndStatus(ps.getId(), WarrantyRequestStatus.COMPLETED);
            if (replacementReqs != null) {
                for (WarrantyRequest req : replacementReqs) {
                    if (req.getWarrantyId() == null) {
                        continue;
                    }
                    warrantyRepository.findById(req.getWarrantyId())
                            .map(Warranty::getOrderItemSerialId)
                            .ifPresent(oisId -> triggerSerialByOisId.putIfAbsent(oisId, ps));
                }
            }
        }

        for (Map.Entry<Long, ProductSerial> entry : triggerSerialByOisId.entrySet()) {
            Long orderItemSerialId = entry.getKey();
            ProductSerial triggerSerial = entry.getValue();

            if (hasActiveInheritedReplacementSerial(orderItemSerialId, batchById)) {
                continue;
            }

            List<Warranty> warranties = warrantyRepository.findByOrderItemSerialId(orderItemSerialId);
            if (warranties == null || warranties.isEmpty()) {
                continue;
            }

            String reason = "Hủy hiệu lực bảo hành do serial " + triggerSerial.getSerialNumber() + " đã hoàn trả nhà cung cấp.";
            for (Warranty w : warranties) {
                if (!w.isStatus()) {
                    continue;
                }
                w.setStatus(false);
                String nextNote = (w.getNote() == null || w.getNote().isBlank())
                        ? reason
                        : w.getNote() + "; " + reason;
                w.setNote(nextNote.length() > 500 ? nextNote.substring(0, 500) : nextNote);
                warrantyRepository.save(w);

                if (systemLogPublisher != null) {
                    systemLogPublisher.publish(SystemLogCreateCommand.builder()
                            .module(SystemLogModule.WARRANTY)
                            .action(SystemLogAction.UPDATE_STATUS)
                            .resourceType("WARRANTY")
                            .resourceId(w.getId())
                            .resourceCode(triggerSerial.getSerialNumber())
                            .description(reason)
                            .detailMap(SystemLogPublisher.details(
                                    "serialId", triggerSerial.getId(),
                                    "serialNumber", triggerSerial.getSerialNumber(),
                                    "orderItemSerialId", orderItemSerialId,
                                    "newWarrantyStatus", "INACTIVE"
                            ))
                            .build());
                }
            }
        }
    }

    private boolean hasActiveInheritedReplacementSerial(Long orderItemSerialId, Map<Long, ProductSerial> batchById) {
        List<WarrantyRequest> exchanges = warrantyRequestRepository
                .findCompletedExchangesByOrderItemSerialId(orderItemSerialId);
        if (exchanges == null || exchanges.isEmpty()) {
            return false;
        }
        Long latestReplacementId = exchanges.stream()
                .map(WarrantyRequest::getReplacementSerialId)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
        if (latestReplacementId == null) {
            return false;
        }
        ProductSerial latestReplacement = batchById.containsKey(latestReplacementId)
                ? batchById.get(latestReplacementId)
                : productSerialRepository.findById(latestReplacementId).orElse(null);
        return latestReplacement != null && !isReturnedAndTerminated(latestReplacement);
    }
}
