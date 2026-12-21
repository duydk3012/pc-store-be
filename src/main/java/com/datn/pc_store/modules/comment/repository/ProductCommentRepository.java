package com.datn.pc_store.modules.comment.repository;

import com.datn.pc_store.modules.comment.entity.ProductComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.*;
import java.util.Optional;

public interface ProductCommentRepository extends JpaRepository<ProductComment, Long> {
    Optional<ProductComment> findByIdAndProductId(Long id, Long productId);
    Page<ProductComment> findByProductIdAndParentIdIsNull(Long productId, Pageable pageable);
    Page<ProductComment> findByProductIdAndParentId(Long productId, Long parentId, Pageable pageable);

    @Query("""
        SELECT c FROM ProductComment c
        WHERE c.parentId IS NULL
          AND c.isDeleted = false
          AND (:productId IS NULL OR c.productId = :productId)
          AND (:keyword IS NULL OR :keyword = ''
               OR LOWER(COALESCE(c.content, '')) LIKE LOWER(CONCAT('%', :keyword, '%')))
    """)
    Page<ProductComment> searchAdminRootComments(
            @Param("productId") Long productId,
            @Param("keyword") String keyword,
            Pageable pageable
    );
}
