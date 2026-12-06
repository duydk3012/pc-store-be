package com.datn.pc_store.modules.goodsreceipt.service;

import com.datn.pc_store.common.dto.PageResponse;
import com.datn.pc_store.common.exception.BadRequestException;
import com.datn.pc_store.common.exception.ResourceNotFoundException;
import com.datn.pc_store.common.util.PaginationUtils;
import com.datn.pc_store.modules.goodsreceipt.dto.ProductSerialResponse;
import com.datn.pc_store.modules.goodsreceipt.entity.ProductSerial;
import com.datn.pc_store.modules.goodsreceipt.enums.ProductSerialStatus;
import com.datn.pc_store.modules.goodsreceipt.mapper.GoodsReceiptMapper;
import com.datn.pc_store.modules.goodsreceipt.repository.ProductSerialRepository;
import com.datn.pc_store.modules.order.repository.OrderItemSerialRepository;
import com.datn.pc_store.modules.product.repository.ProductRepository;
import com.datn.pc_store.modules.product.service.ProductStockService;
import com.datn.pc_store.modules.suppliers.repository.SupplierRepository;
import com.datn.pc_store.modules.systemlog.dto.SystemLogCreateCommand;
import com.datn.pc_store.modules.systemlog.enums.SystemLogAction;
import com.datn.pc_store.modules.systemlog.enums.SystemLogModule;
import com.datn.pc_store.modules.systemlog.event.SystemLogPublisher;
import com.datn.pc_store.modules.warranty.repository.WarrantyRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ProductSerialService {
    private static final Set<String> SORTABLE_FIELDS = Set.of(
            "id", "serialNumber", "status", "createdDate", "lastModifiedDate"
    );

    private final ProductSerialRepository productSerialRepository;
    private final GoodsReceiptMapper goodsReceiptMapper;
    private final ProductRepository productRepository;
    private final SupplierRepository supplierRepository;
    private final SystemLogPublisher systemLogPublisher;
    private final OrderItemSerialRepository orderItemSerialRepository;
    private final WarrantyRequestRepository warrantyRequestRepository;
    private final ProductStockService productStockService;

    @Transactional(readOnly = true)
    public ProductSerialResponse getBySerialNumber(String serialNumber) {
        return goodsReceiptMapper.toSerialResponse(
                productSerialRepository.findFirstBySerialNumberAndIsTerminatedFalse(serialNumber)
                        .or(() -> productSerialRepository.findFirstBySerialNumberOrderByCreatedDateDesc(serialNumber))
                        .orElseThrow(() -> new ResourceNotFoundException("Serial sản phẩm", "serialNumber", serialNumber))
        );
    }

    @Transactional(readOnly = true)
    public ProductSerialResponse getById(Long id) {
        return goodsReceiptMapper.toSerialResponse(productSerialRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Serial sản phẩm", "id", id)));
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductSerialResponse> getActiveSerialsByProduct(Long productId, ProductSerialStatus status, Pageable pageable) {
        if (!productRepository.existsById(productId)) {
            throw new ResourceNotFoundException("Sản phẩm", "id", productId);
        }
        PaginationUtils.validateSort(pageable, SORTABLE_FIELDS);
        Page<com.datn.pc_store.modules.goodsreceipt.entity.ProductSerial> page =
                productSerialRepository.findActiveSerialsByProduct(productId, status, pageable);
        return PageResponse.of(page.map(goodsReceiptMapper::toSerialResponse));
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductSerialResponse> searchSerials(
            Long supplierId,
            Long productId,
            ProductSerialStatus status,
            String keyword,
            Pageable pageable
    ) {
        if (supplierId != null && !supplierRepository.existsById(supplierId)) {
            throw new ResourceNotFoundException("Nhà cung cấp", "id", supplierId);
        }
        if (productId != null && !productRepository.existsById(productId)) {
            throw new ResourceNotFoundException("Sản phẩm", "id", productId);
        }
        PaginationUtils.validateSort(pageable, SORTABLE_FIELDS);
        String cleanKeyword = (keyword != null && !keyword.trim().isEmpty()) ? keyword.trim() : null;
        Page<ProductSerial> page = productSerialRepository.searchSerials(
                supplierId, productId, status, cleanKeyword, pageable
        );
        return PageResponse.of(page.map(goodsReceiptMapper::toSerialResponse));
    }

    private static final Set<ProductSerialStatus> WAREHOUSE_EDITABLE_STATUSES = Set.of(
            ProductSerialStatus.GOOD_CONDITION,
            ProductSerialStatus.DEFECTIVE,
            ProductSerialStatus.IN_STOCK,
            ProductSerialStatus.PENDING_RETURN
    );

    @Transactional
    public ProductSerialResponse updateStatus(Long id, ProductSerialStatus newStatus) {
        ProductSerial ps = productSerialRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Serial sản phẩm", "id", id));
        ProductSerialStatus oldStatus = ps.getStatus();
        validateManualStatusChange(ps, newStatus);
        ps.setStatus(newStatus);
        ProductSerial saved = productSerialRepository.save(ps);
        if (productStockService != null && saved.getProductId() != null
                && (oldStatus == ProductSerialStatus.IN_STOCK || newStatus == ProductSerialStatus.IN_STOCK)) {
            productStockService.syncProductStockStatus(List.of(saved.getProductId()));
        }
        if (systemLogPublisher != null) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.PRODUCT_SERIAL)
                    .action(SystemLogAction.UPDATE_STATUS)
                    .resourceType("PRODUCT_SERIAL")
                    .resourceId(saved.getId())
                    .resourceCode(saved.getSerialNumber())
                    .description("Cập nhật trạng thái serial " + saved.getSerialNumber() + " từ " + oldStatus + " sang " + newStatus)
                    .detailMap(SystemLogPublisher.details(
                            "oldStatus", oldStatus != null ? oldStatus.name() : null,
                            "newStatus", newStatus != null ? newStatus.name() : null
                    ))
                    .build());
        }
        return goodsReceiptMapper.toSerialResponse(saved);
    }

    @Transactional
    public List<ProductSerialResponse> bulkUpdateStatus(List<String> serialNumbers, ProductSerialStatus newStatus) {
        if (serialNumbers == null || serialNumbers.isEmpty()) {
            return List.of();
        }
        Set<String> cleanNumbers = serialNumbers.stream()
                .filter(s -> s != null && !s.isBlank())
                .map(String::trim)
                .collect(java.util.stream.Collectors.toSet());
        if (cleanNumbers.isEmpty()) {
            return List.of();
        }
        List<ProductSerial> serials = productSerialRepository.lockActiveBySerialNumbers(cleanNumbers);
        Set<Long> stockSyncProductIds = new HashSet<>();
        for (ProductSerial ps : serials) {
            ProductSerialStatus oldStatus = ps.getStatus();
            validateManualStatusChange(ps, newStatus);
            ps.setStatus(newStatus);
            if (ps.getProductId() != null
                    && (oldStatus == ProductSerialStatus.IN_STOCK || newStatus == ProductSerialStatus.IN_STOCK)) {
                stockSyncProductIds.add(ps.getProductId());
            }
        }
        List<ProductSerial> saved = productSerialRepository.saveAll(serials);
        if (productStockService != null && !stockSyncProductIds.isEmpty()) {
            productStockService.syncProductStockStatus(stockSyncProductIds);
        }
        if (systemLogPublisher != null && !saved.isEmpty()) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.PRODUCT_SERIAL)
                    .action(SystemLogAction.UPDATE_STATUS)
                    .resourceType("PRODUCT_SERIAL")
                    .description("Cập nhật hàng loạt trạng thái " + saved.size() + " serial sang " + newStatus)
                    .detailMap(SystemLogPublisher.details(
                            "count", saved.size(),
                            "newStatus", newStatus != null ? newStatus.name() : null,
                            "serialNumbers", saved.stream().map(ProductSerial::getSerialNumber).toList()
                    ))
                    .build());
        }
        return saved.stream().map(goodsReceiptMapper::toSerialResponse).toList();
    }

    private void validateManualStatusChange(ProductSerial ps, ProductSerialStatus newStatus) {
        if (ps.isTerminated()) {
            throw new BadRequestException("Serial '" + ps.getSerialNumber() + "' đã kết thúc, không thể thay đổi trạng thái.");
        }
        if (!WAREHOUSE_EDITABLE_STATUSES.contains(ps.getStatus())) {
            throw new BadRequestException("Serial '" + ps.getSerialNumber() + "' đang thuộc quy trình "
                    + ps.getStatus() + ", không thể cập nhật thủ công.");
        }
        if (!WAREHOUSE_EDITABLE_STATUSES.contains(newStatus)) {
            throw new BadRequestException("Không thể chuyển thủ công serial sang trạng thái quy trình: " + newStatus);
        }
        if (ps.getStatus() == ProductSerialStatus.DEFECTIVE
                && (newStatus == ProductSerialStatus.IN_STOCK || newStatus == ProductSerialStatus.GOOD_CONDITION)) {
            boolean soldOrRetiredFromWarranty =
                    (orderItemSerialRepository != null && orderItemSerialRepository.existsByProductSerialId(ps.getId()))
                    || (warrantyRequestRepository != null && warrantyRequestRepository.existsByDefectiveSerialId(ps.getId()));
            if (soldOrRetiredFromWarranty) {
                throw new BadRequestException(
                        "Serial lỗi thu hồi từ bảo hành đổi 1:1 chỉ được chuyển sang quy trình hoàn trả nhà cung cấp, không thể nhập lại kho bán mới."
                );
            }
        }
    }
}
