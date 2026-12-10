package com.datn.pc_store.modules.product.service;

import com.datn.pc_store.modules.goodsreceipt.enums.ProductSerialStatus;
import com.datn.pc_store.modules.goodsreceipt.repository.ProductSerialRepository;
import com.datn.pc_store.modules.order.repository.OrderItemRepository;
import com.datn.pc_store.modules.product.entity.BuildingPc;
import com.datn.pc_store.modules.product.entity.Product;
import com.datn.pc_store.modules.product.enums.ProductStatus;
import com.datn.pc_store.modules.product.repository.BuildingPcRepository;
import com.datn.pc_store.modules.product.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Dịch vụ tính toán tồn kho khả dụng (availableStock) dựa trên serial IN_STOCK
 * trừ đi số lượng đã đặt trong các đơn hàng đang hoạt động (PENDING/CONFIRMED) chưa gán serial.
 * Với sản phẩm PC có cấu hình linh kiện (building_pc), tồn kho khả dụng được tính theo tổ hợp linh kiện:
 * min(floor(availableStock(component) / requiredQuantity)),
 * đồng thời đồng bộ tự động trạng thái ACTIVE <-> OUT_OF_STOCK của cả linh kiện và bộ PC.
 */
@Service
@RequiredArgsConstructor
public class ProductStockService {

    private final ProductSerialRepository productSerialRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductRepository productRepository;
    private final BuildingPcRepository buildingPcRepository;

    @Transactional(readOnly = true)
    public Map<Long, Integer> computeRawSellableStockMap(Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        List<Long> distinctIds = productIds.stream().distinct().toList();

        Map<Long, List<BuildingPc>> pcComponentsMap = new HashMap<>();
        if (buildingPcRepository != null) {
            List<BuildingPc> links = buildingPcRepository.findByPcIdIn(distinctIds);
            if (links != null) {
                for (BuildingPc link : links) {
                    if (link != null && link.getPcId() != null && link.getProductId() != null) {
                        pcComponentsMap.computeIfAbsent(link.getPcId(), k -> new ArrayList<>()).add(link);
                    }
                }
            }
        }

        Set<Long> leafProductIds = new LinkedHashSet<>();
        Set<Long> componentIds = new LinkedHashSet<>();
        for (Long pid : distinctIds) {
            List<BuildingPc> components = pcComponentsMap.get(pid);
            if (components != null && !components.isEmpty()) {
                for (BuildingPc comp : components) {
                    leafProductIds.add(comp.getProductId());
                    componentIds.add(comp.getProductId());
                }
            } else {
                leafProductIds.add(pid);
            }
        }

        Map<Long, Integer> leafStockMap = computeLeafSellableStockMap(leafProductIds);

        Map<Long, Product> componentProductMap = Map.of();
        if (!componentIds.isEmpty() && productRepository != null) {
            List<Product> compProducts = productRepository.findAllById(componentIds);
            if (compProducts != null && !compProducts.isEmpty()) {
                componentProductMap = compProducts.stream()
                        .filter(p -> p != null && p.getId() != null)
                        .collect(Collectors.toMap(Product::getId, p -> p, (a, b) -> a));
            }
        }

        Map<Long, Integer> result = new HashMap<>();
        for (Long pid : distinctIds) {
            List<BuildingPc> components = pcComponentsMap.get(pid);
            if (components != null && !components.isEmpty()) {
                int maxPcCount = Integer.MAX_VALUE;
                for (BuildingPc comp : components) {
                    int requiredQty = comp.getQuantity() != null && comp.getQuantity() > 0 ? comp.getQuantity() : 1;
                    Product compProduct = componentProductMap.get(comp.getProductId());
                    if (compProduct != null && (compProduct.isDeleted() || compProduct.getStatus() == ProductStatus.INACTIVE)) {
                        maxPcCount = 0;
                        break;
                    }
                    int compAvailable = leafStockMap.getOrDefault(comp.getProductId(), 0);
                    int possible = compAvailable / requiredQty;
                    if (possible < maxPcCount) {
                        maxPcCount = possible;
                    }
                    if (maxPcCount == 0) {
                        break;
                    }
                }
                result.put(pid, maxPcCount == Integer.MAX_VALUE ? 0 : Math.max(0, maxPcCount));
            } else {
                result.put(pid, leafStockMap.getOrDefault(pid, 0));
            }
        }
        return result;
    }

    private Map<Long, Integer> computeLeafSellableStockMap(Collection<Long> leafIds) {
        if (leafIds == null || leafIds.isEmpty()) {
            return Map.of();
        }
        List<Long> distinctLeafIds = leafIds.stream().distinct().toList();

        Map<Long, Long> inStockMap = new HashMap<>();
        List<Object[]> serialCounts = productSerialRepository.countActiveSerialsByProductIdsAndStatus(
                distinctLeafIds, ProductSerialStatus.IN_STOCK
        );
        if (serialCounts != null) {
            for (Object[] row : serialCounts) {
                if (row != null && row.length >= 2 && row[0] != null && row[1] != null) {
                    long pid = ((Number) row[0]).longValue();
                    long count = ((Number) row[1]).longValue();
                    inStockMap.put(pid, count);
                }
            }
        }

        Map<Long, Long> reservedMap = new HashMap<>();
        List<Object[]> reservedCounts = orderItemRepository.sumUnassignedOrderedQuantitiesByProductIds(distinctLeafIds);
        if (reservedCounts != null) {
            for (Object[] row : reservedCounts) {
                if (row != null && row.length >= 2 && row[0] != null && row[1] != null) {
                    long pid = ((Number) row[0]).longValue();
                    long qty = ((Number) row[1]).longValue();
                    reservedMap.merge(pid, qty, Long::sum);
                }
            }
        }

        List<Object[]> pcReservedCounts = orderItemRepository.sumUnassignedPcComponentQuantitiesByComponentIds(distinctLeafIds);
        if (pcReservedCounts != null) {
            for (Object[] row : pcReservedCounts) {
                if (row != null && row.length >= 2 && row[0] != null && row[1] != null) {
                    long pid = ((Number) row[0]).longValue();
                    long qty = ((Number) row[1]).longValue();
                    reservedMap.merge(pid, qty, Long::sum);
                }
            }
        }

        Map<Long, Integer> result = new HashMap<>();
        for (Long pid : distinctLeafIds) {
            long inStock = inStockMap.getOrDefault(pid, 0L);
            long reserved = reservedMap.getOrDefault(pid, 0L);
            int available = (int) Math.max(0L, inStock - reserved);
            result.put(pid, available);
        }
        return result;
    }

    @Transactional(readOnly = true)
    public Map<Long, Integer> getAvailableStockMap(Collection<Product> products) {
        if (products == null || products.isEmpty()) {
            return Map.of();
        }
        List<Long> activeIds = products.stream()
                .filter(p -> p != null && !p.isDeleted() && p.getStatus() == ProductStatus.ACTIVE)
                .map(Product::getId)
                .distinct()
                .toList();

        Map<Long, Integer> rawMap = activeIds.isEmpty() ? Map.of() : computeRawSellableStockMap(activeIds);
        Map<Long, Integer> result = new HashMap<>();
        for (Product product : products) {
            if (product == null || product.getId() == null) {
                continue;
            }
            if (product.isDeleted() || product.getStatus() != ProductStatus.ACTIVE) {
                result.put(product.getId(), 0);
            } else {
                result.put(product.getId(), rawMap.getOrDefault(product.getId(), 0));
            }
        }
        return result;
    }

    @Transactional(readOnly = true)
    public int getAvailableStock(Product product) {
        if (product == null || product.isDeleted() || product.getStatus() != ProductStatus.ACTIVE) {
            return 0;
        }
        return computeRawSellableStockMap(List.of(product.getId())).getOrDefault(product.getId(), 0);
    }

    @Transactional
    public void syncProductStockStatus(Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return;
        }
        Set<Long> expandedIds = new LinkedHashSet<>(productIds);
        if (buildingPcRepository != null) {
            // Nếu có linh kiện thay đổi tồn kho -> đồng bộ thêm trạng thái các bộ PC chứa linh kiện đó
            List<BuildingPc> parentPcLinks = buildingPcRepository.findByProductIdIn(productIds);
            if (parentPcLinks != null) {
                for (BuildingPc link : parentPcLinks) {
                    if (link != null && link.getPcId() != null) {
                        expandedIds.add(link.getPcId());
                    }
                }
            }
            // Nếu có bộ PC thay đổi (đặt đơn/hủy đơn) -> đồng bộ thêm các linh kiện cấu thành
            List<BuildingPc> childCompLinks = buildingPcRepository.findByPcIdIn(productIds);
            if (childCompLinks != null) {
                for (BuildingPc link : childCompLinks) {
                    if (link != null && link.getProductId() != null) {
                        expandedIds.add(link.getProductId());
                    }
                }
            }
        }

        List<Long> sortedIds = expandedIds.stream().distinct().sorted().toList();
        List<Product> products = productRepository.findAllByIdForUpdate(sortedIds);
        if (products.isEmpty()) {
            return;
        }
        Map<Long, Integer> rawMap = computeRawSellableStockMap(sortedIds);
        List<Product> changed = new ArrayList<>();
        for (Product product : products) {
            if (product.getStatus() == ProductStatus.INACTIVE) {
                continue;
            }
            int available = rawMap.getOrDefault(product.getId(), 0);
            if (product.getStatus() == ProductStatus.ACTIVE && available == 0) {
                product.setStatus(ProductStatus.OUT_OF_STOCK);
                changed.add(product);
            } else if (product.getStatus() == ProductStatus.OUT_OF_STOCK && available > 0) {
                product.setStatus(ProductStatus.ACTIVE);
                changed.add(product);
            }
        }
        if (!changed.isEmpty()) {
            productRepository.saveAllAndFlush(changed);
        }
    }
}
