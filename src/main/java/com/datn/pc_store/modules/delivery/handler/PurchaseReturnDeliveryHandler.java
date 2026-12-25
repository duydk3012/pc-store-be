package com.datn.pc_store.modules.delivery.handler;

import com.datn.pc_store.common.exception.BadRequestException;
import com.datn.pc_store.common.exception.ResourceNotFoundException;
import com.datn.pc_store.modules.delivery.enums.DeliveryResourceType;
import com.datn.pc_store.modules.delivery.enums.DeliveryStatus;
import com.datn.pc_store.modules.goodsreceipt.entity.ProductSerial;
import com.datn.pc_store.modules.goodsreceipt.enums.ProductSerialStatus;
import com.datn.pc_store.modules.purchasereturn.entity.PurchaseReturn;
import com.datn.pc_store.modules.purchasereturn.entity.PurchaseReturnItem;
import com.datn.pc_store.modules.purchasereturn.enums.PurchaseReturnStatus;
import com.datn.pc_store.modules.purchasereturn.repository.PurchaseReturnRepository;
import com.datn.pc_store.modules.systemlog.dto.SystemLogCreateCommand;
import com.datn.pc_store.modules.systemlog.enums.SystemLogAction;
import com.datn.pc_store.modules.systemlog.enums.SystemLogModule;
import com.datn.pc_store.modules.systemlog.event.SystemLogPublisher;
import com.datn.pc_store.modules.warranty.service.WarrantyTerminationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class PurchaseReturnDeliveryHandler implements DeliveryResourceHandler {
    private final PurchaseReturnRepository purchaseReturnRepository;
    private final SystemLogPublisher systemLogPublisher;
    private final WarrantyTerminationService warrantyTerminationService;

    @Override
    public DeliveryResourceType getResourceType() {
        return DeliveryResourceType.PURCHASE_RETURN;
    }

    @Override
    public void startDelivery(Long resourceId) {
        PurchaseReturn purchaseReturn = lockReturn(resourceId);
        if (purchaseReturn.getStatus() == PurchaseReturnStatus.PENDING) {
            purchaseReturn.startDelivery();
        } else if (purchaseReturn.getStatus() != PurchaseReturnStatus.DELIVERING) {
            throw new BadRequestException("Chỉ có thể lập vận đơn cho phiếu hoàn PENDING hoặc DELIVERING.");
        }
    }

    @Override
    public String getResourceCode(Long resourceId) {
        return purchaseReturnRepository.findById(resourceId).map(PurchaseReturn::getCode).orElse(null);
    }

    @Override
    public Map<Long, String> getResourceCodes(Collection<Long> resourceIds) {
        if (resourceIds == null || resourceIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> codes = new HashMap<>();
        for (PurchaseReturn pr : purchaseReturnRepository.findAllById(resourceIds)) {
            codes.put(pr.getId(), pr.getCode());
        }
        return codes;
    }

    @Override
    public void onTerminalStatus(Long resourceId, DeliveryStatus status) {
        PurchaseReturn purchaseReturn = lockReturn(resourceId);
        if (purchaseReturn.getStatus() != PurchaseReturnStatus.DELIVERING) {
            throw new BadRequestException("Phiếu hoàn trả phải ở trạng thái DELIVERING để kết thúc giao hàng.");
        }

        boolean delivered = status == DeliveryStatus.DELIVERED;
        purchaseReturn.setStatus(delivered ? PurchaseReturnStatus.COMPLETED : PurchaseReturnStatus.RETURNED);
        List<ProductSerial> terminatedSerials = new ArrayList<>();
        for (PurchaseReturnItem item : purchaseReturn.getItems()) {
            if (item.getProductSerial() != null) {
                item.getProductSerial().setStatus(delivered
                        ? ProductSerialStatus.RETURNED
                        : ProductSerialStatus.DEFECTIVE);
                item.getProductSerial().setTerminated(delivered);
                if (delivered) {
                    terminatedSerials.add(item.getProductSerial());
                }
            }
        }
        if (delivered && warrantyTerminationService != null && !terminatedSerials.isEmpty()) {
            warrantyTerminationService.deactivateWarrantiesForReturnedSerials(terminatedSerials);
        }
        if (systemLogPublisher != null) {
            PurchaseReturnStatus newStatus = purchaseReturn.getStatus();
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.PURCHASE_RETURN)
                    .action(SystemLogAction.UPDATE_STATUS)
                    .resourceType("PURCHASE_RETURN")
                    .resourceId(purchaseReturn.getId())
                    .resourceCode(purchaseReturn.getCode())
                    .description("Cập nhật trạng thái phiếu hoàn trả NCC " + purchaseReturn.getCode() + " sang " + newStatus + " theo kết quả giao vận")
                    .detailMap(SystemLogPublisher.details(
                            "oldStatus", PurchaseReturnStatus.DELIVERING.name(),
                            "newStatus", newStatus != null ? newStatus.name() : null,
                            "deliveryStatus", status != null ? status.name() : null
                    ))
                    .build());
        }
    }

    private PurchaseReturn lockReturn(Long id) {
        return purchaseReturnRepository.findForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Phiếu hoàn trả", "id", id));
    }
}
