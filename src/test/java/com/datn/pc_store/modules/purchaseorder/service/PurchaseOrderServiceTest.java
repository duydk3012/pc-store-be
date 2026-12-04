package com.datn.pc_store.modules.purchaseorder.service;

import com.datn.pc_store.common.exception.ConflictException;
import com.datn.pc_store.modules.product.entity.Product;
import com.datn.pc_store.modules.product.enums.ProductStatus;
import com.datn.pc_store.modules.product.repository.ProductRepository;
import com.datn.pc_store.modules.purchaseorder.dto.PurchaseOrderResponse;
import com.datn.pc_store.modules.purchaseorder.entity.PurchaseOrder;
import com.datn.pc_store.modules.purchaseorder.entity.PurchaseOrderItem;
import com.datn.pc_store.modules.purchaseorder.enums.PurchaseOrderStatus;
import com.datn.pc_store.modules.purchaseorder.mapper.PurchaseOrderMapper;
import com.datn.pc_store.modules.purchaseorder.repository.PurchaseOrderRepository;
import com.datn.pc_store.modules.suppliers.entity.Supplier;
import com.datn.pc_store.modules.suppliers.enums.SupplierStatus;
import com.datn.pc_store.modules.suppliers.repository.SupplierRepository;
import com.datn.pc_store.modules.systemlog.event.SystemLogPublisher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PurchaseOrderServiceTest {

    @Mock
    private PurchaseOrderRepository purchaseOrderRepository;
    @Mock
    private SupplierRepository supplierRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private PurchaseOrderMapper purchaseOrderMapper;
    @Mock
    private SystemLogPublisher systemLogPublisher;

    @InjectMocks
    private PurchaseOrderService purchaseOrderService;

    private PurchaseOrder buildOrder(PurchaseOrderStatus status, int quantityReceived) {
        PurchaseOrderItem item = PurchaseOrderItem.builder()
                .id(10L)
                .productId(100L)
                .quantityOrder(5)
                .unitCost(1_000_000L)
                .quantityReceived(quantityReceived)
                .subtotal(5_000_000L)
                .build();
        PurchaseOrder order = PurchaseOrder.builder()
                .id(1L)
                .code("PO-001")
                .supplierId(2L)
                .orderDate(Instant.parse("2026-10-01T00:00:00Z"))
                .expectedDate(Instant.parse("2026-10-05T00:00:00Z"))
                .status(status)
                .totalAmount(5_000_000L)
                .items(List.of(item))
                .build();
        item.setPurchaseOrder(order);
        return order;
    }

    @Test
    @DisplayName("DRAFT chuyển thẳng sang APPROVED thành công khi đơn hợp lệ")
    void updateStatusDraftToApprovedSucceeds() {
        PurchaseOrder order = buildOrder(PurchaseOrderStatus.DRAFT, 0);
        when(purchaseOrderRepository.findForUpdate(1L)).thenReturn(Optional.of(order));
        when(supplierRepository.findById(2L)).thenReturn(Optional.of(
                Supplier.builder().id(2L).status(SupplierStatus.ACTIVE).build()));
        when(productRepository.findAllById(Set.of(100L))).thenReturn(List.of(
                Product.builder().id(100L).code("SP-1").status(ProductStatus.ACTIVE).build()));
        when(purchaseOrderRepository.countReceipts(1L)).thenReturn(0L);
        when(purchaseOrderRepository.saveAndFlush(any(PurchaseOrder.class))).thenAnswer(inv -> inv.getArgument(0));
        when(purchaseOrderMapper.toResponse(any(PurchaseOrder.class))).thenAnswer(inv -> {
            PurchaseOrder saved = inv.getArgument(0);
            return PurchaseOrderResponse.builder().id(saved.getId()).status(saved.getStatus()).build();
        });

        PurchaseOrderResponse res = purchaseOrderService.updateStatus(1L, PurchaseOrderStatus.APPROVED);

        assertEquals(PurchaseOrderStatus.APPROVED, res.getStatus());
        verify(purchaseOrderRepository).saveAndFlush(order);
    }

    @Test
    @DisplayName("DRAFT không thể chuyển sang CANCELLED (chỉ được xóa đơn nháp)")
    void updateStatusDraftToCancelledThrowsConflict() {
        PurchaseOrder order = buildOrder(PurchaseOrderStatus.DRAFT, 0);
        when(purchaseOrderRepository.findForUpdate(1L)).thenReturn(Optional.of(order));

        assertThrows(ConflictException.class,
                () -> purchaseOrderService.updateStatus(1L, PurchaseOrderStatus.CANCELLED));
        verify(purchaseOrderRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("APPROVED chuyển sang CANCELLED thành công khi chưa phát sinh phiếu nhập nào")
    void updateStatusApprovedToCancelledSucceedsWhenNoReceipts() {
        PurchaseOrder order = buildOrder(PurchaseOrderStatus.APPROVED, 0);
        when(purchaseOrderRepository.findForUpdate(1L)).thenReturn(Optional.of(order));
        when(purchaseOrderRepository.countReceipts(1L)).thenReturn(0L);
        when(purchaseOrderRepository.saveAndFlush(any(PurchaseOrder.class))).thenAnswer(inv -> inv.getArgument(0));
        when(purchaseOrderMapper.toResponse(any(PurchaseOrder.class))).thenAnswer(inv -> {
            PurchaseOrder saved = inv.getArgument(0);
            return PurchaseOrderResponse.builder().id(saved.getId()).status(saved.getStatus()).build();
        });

        PurchaseOrderResponse res = purchaseOrderService.updateStatus(1L, PurchaseOrderStatus.CANCELLED);

        assertEquals(PurchaseOrderStatus.CANCELLED, res.getStatus());
        verify(purchaseOrderRepository).countReceipts(1L);
    }

    @Test
    @DisplayName("APPROVED không thể chuyển sang CANCELLED nếu đã từng tạo phiếu nhập")
    void updateStatusApprovedToCancelledThrowsWhenReceiptExists() {
        PurchaseOrder order = buildOrder(PurchaseOrderStatus.APPROVED, 0);
        when(purchaseOrderRepository.findForUpdate(1L)).thenReturn(Optional.of(order));
        when(purchaseOrderRepository.countReceipts(1L)).thenReturn(1L);

        assertThrows(ConflictException.class,
                () -> purchaseOrderService.updateStatus(1L, PurchaseOrderStatus.CANCELLED));
        verify(purchaseOrderRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("APPROVED chuyển sang RECEIVED thành công khi đã nhận đủ và khớp phiếu nhập xác nhận")
    void updateStatusApprovedToReceivedSucceeds() {
        PurchaseOrder order = buildOrder(PurchaseOrderStatus.APPROVED, 5);
        when(purchaseOrderRepository.findForUpdate(1L)).thenReturn(Optional.of(order));
        when(purchaseOrderRepository.countPendingReceipts(1L)).thenReturn(0L);
        when(purchaseOrderRepository.findConfirmedReceivedQuantities(1L))
                .thenReturn(List.<Object[]>of(new Object[]{10L, 5L}));
        when(purchaseOrderRepository.saveAndFlush(any(PurchaseOrder.class))).thenAnswer(inv -> inv.getArgument(0));
        when(purchaseOrderMapper.toResponse(any(PurchaseOrder.class))).thenAnswer(inv -> {
            PurchaseOrder saved = inv.getArgument(0);
            return PurchaseOrderResponse.builder().id(saved.getId()).status(saved.getStatus()).build();
        });

        PurchaseOrderResponse res = purchaseOrderService.updateStatus(1L, PurchaseOrderStatus.RECEIVED);

        assertEquals(PurchaseOrderStatus.RECEIVED, res.getStatus());
    }

    @Test
    @DisplayName("Chỉ đơn ở trạng thái DRAFT mới được phép xóa mềm")
    void deleteOrderOnlyAllowedInDraft() {
        PurchaseOrder draft = buildOrder(PurchaseOrderStatus.DRAFT, 0);
        when(purchaseOrderRepository.findForUpdate(1L)).thenReturn(Optional.of(draft));
        when(purchaseOrderRepository.countReceipts(1L)).thenReturn(0L);
        when(purchaseOrderRepository.saveAndFlush(any(PurchaseOrder.class))).thenAnswer(inv -> inv.getArgument(0));

        purchaseOrderService.deleteOrder(1L);
        assertTrue(draft.isDeleted());

        PurchaseOrder approved = buildOrder(PurchaseOrderStatus.APPROVED, 0);
        when(purchaseOrderRepository.findForUpdate(2L)).thenReturn(Optional.of(approved));

        assertThrows(ConflictException.class, () -> purchaseOrderService.deleteOrder(2L));
    }
}
