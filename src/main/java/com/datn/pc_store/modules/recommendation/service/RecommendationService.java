package com.datn.pc_store.modules.recommendation.service;

import com.datn.pc_store.common.exception.ResourceNotFoundException;
import com.datn.pc_store.modules.recommendation.dto.RecommendationModelInfoResponse;
import com.datn.pc_store.modules.recommendation.dto.RecommendedProductResponse;
import com.datn.pc_store.modules.recommendation.engine.HybridRecommendationModel;
import com.datn.pc_store.modules.recommendation.engine.ProductFeatureRecord;
import com.datn.pc_store.modules.recommendation.repository.RecommendationDataRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Dịch vụ quản lý vòng đời chỉ mục mô hình Hybrid Recommendation trong bộ nhớ (TTL 10 phút)
 * và phục vụ các API gợi ý sản phẩm.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecommendationService {

    private static final Duration MODEL_TTL = Duration.ofMinutes(10);
    private static final int DEFAULT_LIMIT = 8;
    private static final int MAX_LIMIT = 24;

    private final RecommendationDataRepository dataRepository;
    private final ObjectMapper objectMapper;

    private volatile HybridRecommendationModel cachedModel;

    @Transactional(readOnly = true)
    public List<RecommendedProductResponse> getSimilarProducts(Long productId, Integer limit) {
        HybridRecommendationModel model = getOrBuildModel();
        if (!model.containsProduct(productId)) {
            throw new ResourceNotFoundException("Sản phẩm", "id", productId);
        }
        return model.recommendSimilar(productId, normalizeLimit(limit, DEFAULT_LIMIT));
    }

    @Transactional(readOnly = true)
    public List<RecommendedProductResponse> getBoughtTogetherProducts(Long productId, Integer limit) {
        HybridRecommendationModel model = getOrBuildModel();
        if (!model.containsProduct(productId)) {
            throw new ResourceNotFoundException("Sản phẩm", "id", productId);
        }
        return model.recommendBoughtTogether(productId, normalizeLimit(limit, 6));
    }

    @Transactional(readOnly = true)
    public List<RecommendedProductResponse> getPersonalizedRecommendations(Long userId, Integer limit) {
        HybridRecommendationModel model = getOrBuildModel();
        int safeLimit = normalizeLimit(limit, 12);
        if (userId == null) {
            return model.recommendTrending(safeLimit, null, "COLD_START_TRENDING");
        }
        RecommendationDataRepository.UserInteractionProfile profile = dataRepository.loadUserInteractionProfile(userId);
        return model.recommendForUser(profile.interactionWeights(), profile.purchasedProductIds(), safeLimit);
    }

    @Transactional(readOnly = true)
    public List<RecommendedProductResponse> getTrendingProducts(Long categoryId, Integer limit) {
        HybridRecommendationModel model = getOrBuildModel();
        return model.recommendTrending(normalizeLimit(limit, 12), categoryId, "TRENDING_POPULAR");
    }

    @Transactional(readOnly = true)
    public RecommendationModelInfoResponse getModelStatus() {
        return toModelInfo(getOrBuildModel());
    }

    @Transactional(readOnly = true)
    public RecommendationModelInfoResponse refreshModel() {
        HybridRecommendationModel rebuilt = rebuildModelSynchronized();
        return toModelInfo(rebuilt);
    }

    private HybridRecommendationModel getOrBuildModel() {
        HybridRecommendationModel current = this.cachedModel;
        if (current != null && Duration.between(current.getBuiltAt(), Instant.now()).compareTo(MODEL_TTL) < 0) {
            return current;
        }
        return rebuildModelSynchronized();
    }

    private synchronized HybridRecommendationModel rebuildModelSynchronized() {
        List<ProductFeatureRecord> products = dataRepository.loadActiveProducts();
        Map<Long, Set<Long>> baskets = dataRepository.loadCompletedOrderBaskets();
        int warmUsers = dataRepository.countWarmUsers();

        HybridRecommendationModel model = HybridRecommendationModel.build(
                products, baskets, warmUsers, objectMapper
        );
        this.cachedModel = model;
        log.info("Đã xây dựng mô hình {} ({} sản phẩm, {} đặc trưng, {} cặp mua kèm) trong {} ms",
                HybridRecommendationModel.MODEL_NAME,
                model.getIndexedProductCount(),
                model.getVocabularySize(),
                model.getCoPurchasePairCount(),
                model.getBuildTimeMs());
        return model;
    }

    private RecommendationModelInfoResponse toModelInfo(HybridRecommendationModel model) {
        return RecommendationModelInfoResponse.builder()
                .modelName(HybridRecommendationModel.MODEL_NAME)
                .indexedProducts(model.getIndexedProductCount())
                .inStockProducts(model.getInStockProductCount())
                .vocabularySize(model.getVocabularySize())
                .coPurchasePairs(model.getCoPurchasePairCount())
                .warmUsers(model.getWarmUserCount())
                .lastBuiltAt(model.getBuiltAt())
                .buildTimeMs(model.getBuildTimeMs())
                .build();
    }

    private int normalizeLimit(Integer requested, int fallback) {
        if (requested == null || requested <= 0) {
            return fallback;
        }
        return Math.min(requested, MAX_LIMIT);
    }
}
