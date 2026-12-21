package com.datn.pc_store.modules.review.repository;

import com.datn.pc_store.modules.review.entity.ProductReview;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProductReviewRepository extends JpaRepository<ProductReview, Long> {
    Page<ProductReview> findByProductId(Long productId, Pageable pageable);
    Optional<ProductReview> findByIdAndProductId(Long id, Long productId);
    boolean existsByProductIdAndCustomerId(Long productId, Long customerId);

    @Query("""
        SELECT r FROM ProductReview r
        WHERE (:productId IS NULL OR r.productId = :productId)
          AND (:rating IS NULL OR r.rating = :rating)
          AND (:keyword IS NULL OR :keyword = ''
               OR LOWER(COALESCE(r.content, '')) LIKE LOWER(CONCAT('%', :keyword, '%')))
    """)
    Page<ProductReview> searchAdminReviews(
            @Param("productId") Long productId,
            @Param("rating") Byte rating,
            @Param("keyword") String keyword,
            Pageable pageable
    );
}
