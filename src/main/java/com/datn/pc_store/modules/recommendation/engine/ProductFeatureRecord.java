package com.datn.pc_store.modules.recommendation.engine;

import com.datn.pc_store.modules.product.enums.ProductType;

import java.util.Set;

/**
 * Bản ghi bất biến chứa đầy đủ thông tin sản phẩm phục vụ trích xuất vector đặc trưng
 * và xếp hạng trong mô hình gợi ý.
 */
public record ProductFeatureRecord(
        Long id,
        String name,
        String code,
        String slug,
        Long price,
        String imageUrl,
        String specificationJson,
        ProductType productType,
        Long brandId,
        String brandName,
        Long primaryCategoryId,
        String primaryCategoryName,
        Long parentCategoryId,
        Set<Long> allCategoryIds,
        int availableStock,
        double averageRating,
        int reviewCount,
        int soldCount
) {
}
