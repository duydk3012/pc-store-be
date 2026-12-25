package com.datn.pc_store.modules.order.repository;

import com.datn.pc_store.modules.order.entity.OrderItemSerial;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OrderItemSerialRepository extends JpaRepository<OrderItemSerial, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from OrderItemSerial s where s.id = (select w.orderItemSerialId from Warranty w where w.id = :warrantyId)")
    java.util.Optional<OrderItemSerial> lockForWarranty(Long warrantyId);

    List<OrderItemSerial> findAllByOrderItemId(Long orderItemId);

    Optional<OrderItemSerial> findFirstByProductSerialIdOrderByIdDesc(Long productSerialId);

    List<OrderItemSerial> findAllByProductSerialId(Long productSerialId);

    @Query("SELECT ois FROM OrderItemSerial ois JOIN OrderItem oi ON oi.id = ois.orderItemId WHERE oi.order.id = :orderId")
    List<OrderItemSerial> findAllByOrderId(@Param("orderId") Long orderId);

    @Query("SELECT oi.order.id, ois FROM OrderItemSerial ois JOIN OrderItem oi ON oi.id = ois.orderItemId WHERE oi.order.id IN :orderIds")
    List<Object[]> findAllWithOrderIdByOrderIdIn(@Param("orderIds") java.util.Collection<Long> orderIds);

    void deleteAllByOrderItemId(Long orderItemId);

    boolean existsByProductSerialId(Long productSerialId);
}

