package com.datn.pc_store.modules.payment.repository;

import com.datn.pc_store.modules.payment.entity.Payment;
import com.datn.pc_store.modules.payment.enums.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByTransactionCode(String transactionCode);

    Optional<Payment> findFirstByOrderIdOrderByIdDesc(Long orderId);

    List<Payment> findAllByOrderIdOrderByIdDesc(Long orderId);

    List<Payment> findAllByOrderIdInOrderByIdDesc(Collection<Long> orderIds);

    boolean existsByOrderIdAndStatus(Long orderId, PaymentStatus status);

    boolean existsByTransactionCode(String transactionCode);

    @Query("""
        SELECT p FROM Payment p
        LEFT JOIN p.order o
        LEFT JOIN o.user u
        LEFT JOIN p.paymentMethod pm
        WHERE (:status IS NULL OR p.status = :status)
          AND (:methodCode IS NULL OR :methodCode = '' OR UPPER(pm.code) = UPPER(:methodCode))
          AND (:fromDate IS NULL OR COALESCE(p.paidAt, p.createdDate) >= :fromDate)
          AND (:toDate IS NULL OR COALESCE(p.paidAt, p.createdDate) <= :toDate)
          AND (:keyword IS NULL OR :keyword = ''
               OR LOWER(COALESCE(p.transactionCode, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(COALESCE(o.code, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(COALESCE(u.fullName, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(COALESCE(u.username, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR COALESCE(u.phoneNumber, '') LIKE CONCAT('%', :keyword, '%'))
    """)
    Page<Payment> searchPayments(
            @Param("keyword") String keyword,
            @Param("status") PaymentStatus status,
            @Param("methodCode") String methodCode,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            Pageable pageable
    );
}
