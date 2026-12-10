package com.datn.pc_store.modules.order.service;

import com.datn.pc_store.common.exception.BadRequestException;
import com.datn.pc_store.modules.goodsreceipt.entity.ProductSerial;
import com.datn.pc_store.modules.goodsreceipt.enums.ProductSerialStatus;
import com.datn.pc_store.modules.goodsreceipt.repository.ProductSerialRepository;
import com.datn.pc_store.modules.order.dto.OrderItemRequest;
import com.datn.pc_store.modules.order.entity.Order;
import com.datn.pc_store.modules.order.entity.OrderItem;
import com.datn.pc_store.modules.order.entity.OrderItemSerial;
import com.datn.pc_store.modules.order.repository.OrderItemSerialRepository;
import com.datn.pc_store.modules.product.repository.BuildingPcRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class OrderSerialService {
    private final ProductSerialRepository inventory;
    private final OrderItemSerialRepository assignments;
    private final com.datn.pc_store.modules.order.repository.OrderItemRepository orderItems;
    private final BuildingPcRepository buildingPcRepository;

    public void reserve(Order order, List<OrderItemRequest> items) {
        if (items == null || items.isEmpty()) {
            return;
        }
        boolean hasAnySerial = items.stream()
                .anyMatch(it -> it.getSerialNumbers() != null && !it.getSerialNumbers().isEmpty());
        if (!hasAnySerial) {
            return;
        }

        Set<String> numbers = new HashSet<>();
        for (var item : items) {
            if (item.getSerialNumbers() == null || item.getSerialNumbers().isEmpty()) {
                continue;
            }
            if (item.getSerialNumbers().size() != item.getQuantity()) {
                throw new BadRequestException("Phải nhập đủ một serial cho mỗi sản phẩm đặt mua.");
            }
            for (String number : item.getSerialNumbers()) {
                if (!numbers.add(number.trim())) {
                    throw new BadRequestException("Serial xuất hiện nhiều lần trong đơn: " + number);
                }
            }
        }
        if (numbers.isEmpty()) {
            return;
        }

        Map<String, ProductSerial> byNumber = new HashMap<>();
        for (var serial : inventory.lockActiveBySerialNumbers(numbers)) {
            if (byNumber.put(serial.getSerialNumber(), serial) != null) {
                throw new BadRequestException("Có nhiều serial đang hoạt động cùng mã: " + serial.getSerialNumber());
            }
        }
        for (int i = 0; i < items.size(); i++) {
            var itemReq = items.get(i);
            if (itemReq.getSerialNumbers() == null || itemReq.getSerialNumbers().isEmpty()) {
                continue;
            }
            var line = order.getItems().get(i);
            for (String number : itemReq.getSerialNumbers()) {
                ProductSerial serial = byNumber.get(number.trim());
                if (serial == null || !serial.getProductId().equals(line.getProductId())
                        || serial.getStatus() != ProductSerialStatus.IN_STOCK) {
                    throw new BadRequestException("Serial không đúng sản phẩm hoặc không còn trong kho: " + number);
                }
                serial.setStatus(ProductSerialStatus.PACKING);
                assignments.save(OrderItemSerial.builder().orderItemId(line.getId())
                        .productSerialId(serial.getId()).productSerial(serial).build());
            }
        }
    }

    public void verifyAllAssigned(Long orderId) {
        var links = assignments.findAllByOrderId(orderId);
        for (var item : orderItems.findAllByOrderId(orderId)) {
            int expected = expectedSerialCount(item);
            if (links.stream().filter(link -> link.getOrderItemId().equals(item.getId())).count() != expected) {
                throw new BadRequestException("Dòng hàng " + item.getId() + " chưa có đủ serial để giao hàng hoặc hoàn tất đơn.");
            }
        }
    }

    public void markDelivering(Long orderId) {
        for (var link : assignments.findAllByOrderId(orderId)) {
            link.getProductSerial().setStatus(ProductSerialStatus.DELIVERING);
        }
    }

    public void markSold(Long orderId) {
        var links = assignments.findAllByOrderId(orderId);
        for (var item : orderItems.findAllByOrderId(orderId)) {
            int expected = expectedSerialCount(item);
            if (links.stream().filter(link -> link.getOrderItemId().equals(item.getId())).count() != expected) {
                throw new BadRequestException("Dòng hàng " + item.getId() + " chưa có đủ serial để hoàn tất và kích hoạt bảo hành.");
            }
        }
        for (var link : links) {
            link.getProductSerial().setStatus(ProductSerialStatus.SOLD);
        }
    }

    private int expectedSerialCount(OrderItem item) {
        int qty = item.getQuantity() > 0 ? item.getQuantity() : 1;
        if (buildingPcRepository != null && item.getProductId() != null) {
            var components = buildingPcRepository.findByPcId(item.getProductId());
            if (components != null && !components.isEmpty()) {
                int totalPerPc = 0;
                for (var comp : components) {
                    int compQty = comp.getQuantity() != null && comp.getQuantity() > 0 ? comp.getQuantity() : 1;
                    totalPerPc = Math.addExact(totalPerPc, compQty);
                }
                return Math.multiplyExact(totalPerPc, qty);
            }
        }
        return qty;
    }

    public void release(Long orderId) {
        releaseInternal(orderId, false);
    }

    public void releaseIncludingSold(Long orderId) {
        releaseInternal(orderId, true);
    }

    private void releaseInternal(Long orderId, boolean includeSold) {
        for (var link : assignments.findAllByOrderId(orderId)) {
            var serial = link.getProductSerial();
            ProductSerialStatus st = serial.getStatus();
            if (st == ProductSerialStatus.PACKING
                    || st == ProductSerialStatus.DELIVERING
                    || (includeSold && st == ProductSerialStatus.SOLD)) {
                serial.setStatus(ProductSerialStatus.IN_STOCK);
                assignments.delete(link);
            }
        }
    }
}
