package com.datn.pc_store.modules.warranty.repository;

import com.datn.pc_store.modules.warranty.entity.WarrantyRequest;
import com.datn.pc_store.modules.warranty.enums.WarrantyRequestStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface WarrantyRequestRepository extends JpaRepository<WarrantyRequest, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from WarrantyRequest r where r.id = :id")
    Optional<WarrantyRequest> findByIdForUpdate(@Param("id") Long id);

    @Query("""
        select count(r) > 0 from WarrantyRequest r join Warranty w on r.warrantyId = w.id
        where w.orderItemSerialId = :soldSerialId and r.status in :statuses
        """)
    boolean existsForSerial(@Param("soldSerialId") Long soldSerialId, @Param("statuses") Collection<WarrantyRequestStatus> statuses);

    @Query("""
        select r from WarrantyRequest r join Warranty w on w.id = r.warrantyId
        where w.orderItemSerialId = :orderItemSerialId
          and r.status = com.datn.pc_store.modules.warranty.enums.WarrantyRequestStatus.COMPLETED
          and r.resolutionType = com.datn.pc_store.modules.warranty.enums.WarrantyResolutionType.EXCHANGE_1_1
          and r.replacementSerialId is not null
        order by r.exchangedAt desc, r.completedAt desc, r.id desc
        """)
    List<WarrantyRequest> findCompletedExchangesByOrderItemSerialId(@Param("orderItemSerialId") Long orderItemSerialId);

    boolean existsByDefectiveSerialIdAndStatus(Long defectiveSerialId, WarrantyRequestStatus status);

    boolean existsByDefectiveSerialId(Long defectiveSerialId);

    List<WarrantyRequest> findByReplacementSerialIdAndStatus(Long replacementSerialId, WarrantyRequestStatus status);

    @Query("""
        select count(r) > 0 from WarrantyRequest r
        join Warranty w on w.id = r.warrantyId
        join OrderItemSerial ois on ois.id = w.orderItemSerialId
        join OrderItem oi on oi.id = ois.orderItemId
        where oi.order.id = :orderId and r.status in :statuses
        """)
    boolean existsByOrderIdAndStatusIn(@Param("orderId") Long orderId, @Param("statuses") Collection<WarrantyRequestStatus> statuses);

    List<WarrantyRequest> findByWarrantyId(Long warrantyId);

    List<WarrantyRequest> findByWarrantyIdIn(Collection<Long> warrantyIds);

    List<WarrantyRequest> findByWarrantyIdInOrderByCreatedDateAsc(Collection<Long> warrantyIds);

    long countByWarrantyId(Long warrantyId);

    Optional<WarrantyRequest> findByRequestCode(String requestCode);

    @Query("""
        select r from WarrantyRequest r join Warranty w on w.id = r.warrantyId
        join OrderItemSerial s on s.id = w.orderItemSerialId
        join s.productSerial ps
        where lower(ps.serialNumber) = lower(:serialNumber)
        order by r.createdDate desc
        """)
    List<WarrantyRequest> findBySerialNumber(@Param("serialNumber") String serialNumber);
}
