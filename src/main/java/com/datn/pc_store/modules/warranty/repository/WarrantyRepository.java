package com.datn.pc_store.modules.warranty.repository;

import com.datn.pc_store.modules.warranty.dto.WarrantyResponse;
import com.datn.pc_store.modules.warranty.entity.Warranty;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface WarrantyRepository extends JpaRepository<Warranty, Long> {
    interface PolicyMatch {
        Long getOrderItemSerialId();
        Long getPolicyId();
        int getDurationDays();
    }

    @Query(value = """
        select distinct s.id as orderItemSerialId, wp.id as policyId, wp.duration_days as durationDays
        from order_items oi
        join order_item_serial s on s.order_item_id = oi.id
        join product_serials ps on ps.id = s.product_serial_id
        join products p on p.id = ps.product_id
        join warranty_policy wp on wp.is_deleted = 0 and wp.status = 1 and (
            wp.target_type is null
            or (wp.target_type = 0 and exists (
                select 1
                from category_products cp
                join categories c on c.id = cp.category_id and c.is_deleted = 0
                left join categories pc on pc.id = c.parent_id and pc.is_deleted = 0
                where cp.product_id = p.id
                  and (c.id = wp.target_id or c.parent_id = wp.target_id or pc.parent_id = wp.target_id)))
            or (wp.target_type = 1 and wp.target_id = p.id)
            or (wp.target_type = 2 and wp.target_id = p.brand_id))
        where oi.order_id = :orderId and not exists (
            select 1 from warranty w where w.order_item_serial_id = s.id and w.warranty_policy_id = wp.id)
        """, nativeQuery = true)
    List<PolicyMatch> findUnissuedPolicies(@Param("orderId") Long orderId);

    @Query("""
        select new com.datn.pc_store.modules.warranty.dto.WarrantyResponse(
            w.id, oi.id, s.productSerialId, ps.serialNumber, w.warrantyPolicyId, w.startDate, w.endDate, w.status)
        from Warranty w join OrderItemSerial s on s.id = w.orderItemSerialId
        join s.productSerial ps join OrderItem oi on oi.id = s.orderItemId
        where oi.order.id = :orderId order by oi.id, s.id, w.warrantyPolicyId
        """)
    List<WarrantyResponse> findForOrder(@Param("orderId") Long orderId);

    @Query("""
        select w from Warranty w join OrderItemSerial s on s.id = w.orderItemSerialId
        join s.productSerial ps
        where lower(ps.serialNumber) = lower(:serialNumber)
        order by ps.isTerminated asc, w.status desc, w.endDate desc, w.id desc
        """)
    List<Warranty> findBySerialNumber(@Param("serialNumber") String serialNumber);

    @Query("""
        select w from Warranty w
        join OrderItemSerial s on s.id = w.orderItemSerialId
        join OrderItem oi on oi.id = s.orderItemId
        where oi.order.userId = :customerId
        order by w.status desc, w.endDate desc, w.id desc
        """)
    List<Warranty> findAllByCustomerId(@Param("customerId") Long customerId);

    List<Warranty> findByOrderItemSerialId(Long orderItemSerialId);
}
