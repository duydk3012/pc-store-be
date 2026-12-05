package com.datn.pc_store.modules.delivery.handler;

import com.datn.pc_store.common.exception.BadRequestException;
import com.datn.pc_store.common.exception.ResourceNotFoundException;
import com.datn.pc_store.modules.delivery.enums.DeliveryResourceType;
import com.datn.pc_store.modules.delivery.enums.DeliveryStatus;
import com.datn.pc_store.modules.order.entity.Order;
import com.datn.pc_store.modules.order.entity.OrderItem;
import com.datn.pc_store.modules.order.enums.OrderStatus;
import com.datn.pc_store.modules.order.repository.OrderRepository;
import com.datn.pc_store.modules.order.service.InvoiceService;
import com.datn.pc_store.modules.order.service.OrderSerialService;
import com.datn.pc_store.modules.payment.service.PaymentService;
import com.datn.pc_store.modules.product.service.ProductStockService;
import com.datn.pc_store.modules.systemlog.dto.SystemLogCreateCommand;
import com.datn.pc_store.modules.systemlog.enums.SystemLogAction;
import com.datn.pc_store.modules.systemlog.enums.SystemLogModule;
import com.datn.pc_store.modules.systemlog.event.SystemLogPublisher;
import com.datn.pc_store.modules.warranty.service.WarrantyActivationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class OrderDeliveryHandler implements DeliveryResourceHandler {
    private final OrderRepository orderRepository;
    private final OrderSerialService orderSerialService;
    private final WarrantyActivationService warrantyActivationService;
    private final InvoiceService invoiceService;
    private final PaymentService paymentService;
    private final ProductStockService productStockService;
    private final SystemLogPublisher systemLogPublisher;

    @Override
    public DeliveryResourceType getResourceType() {
        return DeliveryResourceType.ORDER;
    }

    @Override
    public void startDelivery(Long resourceId) {
        Order order = lockOrder(resourceId);
        if (order.getStatus() != OrderStatus.CONFIRMED && order.getStatus() != OrderStatus.DELIVERING) {
            throw new BadRequestException("Chỉ có thể lập vận đơn cho đơn hàng CONFIRMED hoặc DELIVERING.");
        }
        orderSerialService.verifyAllAssigned(resourceId);
        order.setStatus(OrderStatus.DELIVERING);
        orderSerialService.markDelivering(resourceId);
    }

    @Override
    public String getResourceCode(Long resourceId) {
        return orderRepository.findById(resourceId).map(Order::getCode).orElse(null);
    }

    @Override
    public Map<Long, String> getResourceCodes(Collection<Long> resourceIds) {
        if (resourceIds == null || resourceIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> codes = new HashMap<>();
        for (Order order : orderRepository.findAllById(resourceIds)) {
            codes.put(order.getId(), order.getCode());
        }
        return codes;
    }

    @Override
    public void onTerminalStatus(Long resourceId, DeliveryStatus status) {
        Order order = lockOrder(resourceId);
        if (order.getStatus() != OrderStatus.DELIVERING) {
            throw new BadRequestException("Đơn hàng phải ở trạng thái DELIVERING để kết thúc giao hàng.");
        }
        if (status == DeliveryStatus.DELIVERED) {
            order.setStatus(OrderStatus.COMPLETED);
            orderSerialService.markSold(resourceId);
            warrantyActivationService.activateForCompletedOrder(order);
            orderRepository.saveAndFlush(order);
            if (productStockService != null && order.getItems() != null && !order.getItems().isEmpty()) {
                List<Long> productIds = order.getItems().stream()
                        .map(OrderItem::getProductId)
                        .distinct()
                        .toList();
                productStockService.syncProductStockStatus(productIds);
            }
            invoiceService.createInvoiceForCompletedOrder(order);
            paymentService.completePaymentForOrder(order);
        } else {
            order.setStatus(OrderStatus.RETURNED);
            orderSerialService.release(resourceId);
            orderRepository.saveAndFlush(order);
            if (productStockService != null && order.getItems() != null && !order.getItems().isEmpty()) {
                List<Long> productIds = order.getItems().stream()
                        .map(OrderItem::getProductId)
                        .distinct()
                        .toList();
                productStockService.syncProductStockStatus(productIds);
            }
            invoiceService.cancelInvoiceForOrder(resourceId);
            paymentService.cancelPendingPaymentsForOrder(resourceId);
        }
        if (systemLogPublisher != null) {
            OrderStatus targetOrderStatus = order.getStatus();
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.ORDER)
                    .action(SystemLogAction.UPDATE_STATUS)
                    .resourceType("ORDER")
                    .resourceId(order.getId())
                    .resourceCode(order.getCode())
                    .description("Cập nhật trạng thái đơn hàng " + order.getCode() + " từ DELIVERING sang " + targetOrderStatus + " theo kết quả giao vận")
                    .detailMap(SystemLogPublisher.details(
                            "oldStatus", OrderStatus.DELIVERING.name(),
                            "newStatus", targetOrderStatus != null ? targetOrderStatus.name() : null,
                            "deliveryStatus", status != null ? status.name() : null
                    ))
                    .build());
        }
    }

    private Order lockOrder(Long id) {
        return orderRepository.findForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Đơn hàng", "id", id));
    }
}
