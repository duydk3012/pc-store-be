package com.datn.pc_store.modules.order.repository;

import com.datn.pc_store.modules.order.entity.OrderItem;
import com.datn.pc_store.modules.order.enums.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    List<OrderItem> findAllByOrderId(Long orderId);

    boolean existsByProductIdAndOrder_UserIdAndOrder_Status(Long productId, Long userId, OrderStatus status);

    @Query(value = """
        SELECT oi.product_id,
               COALESCE(SUM(GREATEST(0, oi.quantity - COALESCE(assigned.cnt, 0))), 0) AS unassignedQty
        FROM order_items oi
        JOIN orders o ON o.id = oi.order_id
        LEFT JOIN (
            SELECT order_item_id, COUNT(id) AS cnt
            FROM order_item_serial
            GROUP BY order_item_id
        ) assigned ON assigned.order_item_id = oi.id
        WHERE oi.product_id IN (:productIds)
          AND o.status IN (0, 1)
        GROUP BY oi.product_id
    """, nativeQuery = true)
    List<Object[]> sumUnassignedOrderedQuantitiesByProductIds(@Param("productIds") Collection<Long> productIds);

    @Query(value = """
        SELECT bp.product_id,
               COALESCE(SUM(GREATEST(0, (oi.quantity * bp.quantity) - COALESCE(assigned_comp.cnt, 0))), 0) AS unassignedQty
        FROM order_items oi
        JOIN orders o ON o.id = oi.order_id
        JOIN building_pc bp ON bp.pc_id = oi.product_id
        LEFT JOIN (
            SELECT ois.order_item_id, ps.product_id, COUNT(ois.id) AS cnt
            FROM order_item_serial ois
            JOIN product_serials ps ON ps.id = ois.product_serial_id
            GROUP BY ois.order_item_id, ps.product_id
        ) assigned_comp ON assigned_comp.order_item_id = oi.id AND assigned_comp.product_id = bp.product_id
        WHERE bp.product_id IN (:productIds)
          AND o.status IN (0, 1)
        GROUP BY bp.product_id
    """, nativeQuery = true)
    List<Object[]> sumUnassignedPcComponentQuantitiesByComponentIds(@Param("productIds") Collection<Long> productIds);
}

