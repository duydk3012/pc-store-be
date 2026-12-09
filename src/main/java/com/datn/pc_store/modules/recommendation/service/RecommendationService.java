package com.datn.pc_store.modules.recommendation.service;

import com.datn.pc_store.common.exception.ResourceNotFoundException;
import com.datn.pc_store.modules.mining.config.MiningProperties;
import com.datn.pc_store.modules.mining.enums.MiningModelType;
import com.datn.pc_store.modules.mining.event.MiningModelActivatedEvent;
import com.datn.pc_store.modules.recommendation.config.RecommendationProperties;
import com.datn.pc_store.modules.recommendation.dto.RecommendationModelInfoResponse;
import com.datn.pc_store.modules.recommendation.dto.RecommendedProductResponse;
import com.datn.pc_store.modules.recommendation.engine.HybridRecommendationModel;
import com.datn.pc_store.modules.recommendation.engine.ProductFeatureRecord;
import com.datn.pc_store.modules.recommendation.repository.RecommendationDataRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Dịch vụ đồng nhất tầng Online Recommendation với tầng Offline SPMF Mining.
 * Tự động làm mới cache in-memory khi có MiningModelActivatedEvent (PRODUCT_CLUSTERING / ASSOCIATION_RULE).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecommendationService {

    private static final Duration MODEL_TTL = Duration.ofMinutes(10);
    private static final int DEFAULT_LIMIT = 8;
    private static final int MAX_LIMIT = 24;
    private static final int MAX_RECENT_IDS = 10;
    private static final int MAX_CONTEXT_ITEMS = 20;

    private final RecommendationDataRepository dataRepository;
    private final RecommendationProperties recommendationProperties;
    private final MiningProperties miningProperties;
    private final ObjectMapper objectMapper;

    private volatile HybridRecommendationModel cachedModel;

    @EventListener
    public void onMiningModelActivated(MiningModelActivatedEvent event) {
        if (event.modelType() == MiningModelType.PRODUCT_CLUSTERING
                || event.modelType() == MiningModelType.ASSOCIATION_RULE) {
            log.info("Nhận sự kiện kích hoạt mô hình SPMF [{} runId={}]: tự động làm mới cache Recommendation.",
                    event.modelType(), event.runId());
            this.cachedModel = null;
        }
    }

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
    public List<RecommendedProductResponse> getCartRecommendations(Long userId, Integer limit) {
        HybridRecommendationModel model = getOrBuildModel();
        int safeLimit = normalizeLimit(limit, 6);
        List<Long> cartProductIds = dataRepository.loadActiveCartProductIds(userId);
        return model.recommendForCart(cartProductIds, safeLimit);
    }

    @Transactional(readOnly = true)
    public List<RecommendedProductResponse> getItemsRecommendations(List<Long> productIds, Integer limit) {
        HybridRecommendationModel model = getOrBuildModel();
        int safeLimit = normalizeLimit(limit, 6);
        if (productIds == null || productIds.isEmpty()) {
            return model.recommendForCart(List.of(), safeLimit);
        }
        List<Long> sanitizedIds = productIds.stream()
                .filter(Objects::nonNull)
                .filter(model::containsProduct)
                .distinct()
                .limit(MAX_CONTEXT_ITEMS)
                .toList();
        return model.recommendForCart(sanitizedIds, safeLimit);
    }

    @Transactional(readOnly = true)
    public List<RecommendedProductResponse> getPersonalizedRecommendations(Long userId, Integer limit) {
        return getPersonalizedRecommendations(userId, null, limit);
    }

    @Transactional(readOnly = true)
    public List<RecommendedProductResponse> getPersonalizedRecommendations(
            Long userId,
            List<Long> recentIds,
            Integer limit
    ) {
        HybridRecommendationModel model = getOrBuildModel();
        int safeLimit = normalizeLimit(limit, 12);
        Map<Long, Double> recentWeights = buildRecentWeights(recentIds, model);

        if (userId == null) {
            if (recentWeights.isEmpty()) {
                return model.recommendTrending(safeLimit, null, "COLD_START_TRENDING");
            }
            Set<Long> excluded = new HashSet<>(recentWeights.keySet());
            List<RecommendedProductResponse> recs = model.recommendForUser(recentWeights, excluded, safeLimit);
            if (recs.isEmpty()) {
                return model.recommendTrending(safeLimit, null, "COLD_START_TRENDING");
            }
            return recs;
        }

        RecommendationDataRepository.UserInteractionProfile profile = dataRepository.loadUserInteractionProfile(
                userId,
                recommendationProperties.isExcludeSeedOrders(),
                miningProperties.getDemoSeedMaxOrderId(),
                miningProperties.getDemoSeedMaxReviewId()
        );
        Map<Long, Double> mergedWeights = new HashMap<>(profile.interactionWeights());
        recentWeights.forEach((pid, w) -> mergedWeights.merge(pid, w, Double::sum));

        if (mergedWeights.isEmpty()) {
            return model.recommendTrending(safeLimit, null, "COLD_START_TRENDING");
        }

        Set<Long> excluded = new HashSet<>(profile.purchasedProductIds());
        excluded.addAll(recentWeights.keySet());
        List<RecommendedProductResponse> recs = model.recommendForUser(mergedWeights, excluded, safeLimit);
        if (recs.isEmpty() && !recentWeights.isEmpty()) {
            return model.recommendForUser(mergedWeights, profile.purchasedProductIds(), safeLimit);
        }
        return recs;
    }

    private Map<Long, Double> buildRecentWeights(List<Long> recentIds, HybridRecommendationModel model) {
        Map<Long, Double> weights = new LinkedHashMap<>();
        if (recentIds == null || recentIds.isEmpty()) {
            return weights;
        }
        int idx = 0;
        for (Long id : recentIds) {
            if (id == null || weights.containsKey(id) || !model.containsProduct(id)) {
                continue;
            }
            double w = Math.max(0.5, 1.2 - 0.08 * idx);
            weights.put(id, w);
            idx++;
            if (idx >= MAX_RECENT_IDS) {
                break;
            }
        }
        return weights;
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
        boolean excludeSeed = recommendationProperties.isExcludeSeedOrders();
        long seedMaxOrderId = miningProperties.getDemoSeedMaxOrderId();
        long seedMaxReviewId = miningProperties.getDemoSeedMaxReviewId();

        List<ProductFeatureRecord> products = dataRepository.loadActiveProducts(excludeSeed, seedMaxOrderId, seedMaxReviewId);
        Map<Long, String> productClusters = dataRepository.loadActiveProductClusters();
        RecommendationDataRepository.ActiveMiningRulesSnapshot rulesSnapshot =
                dataRepository.loadActiveAssociationRules(recommendationProperties.isUseDemoMiningRules());

        // Chỉ fallback sang giỏ đơn hàng thật (id > seedMaxOrderId) khi chưa có luật SPMF active
        Map<Long, Set<Long>> fallbackRealBaskets = rulesSnapshot.rules().isEmpty()
                ? dataRepository.loadRealCompletedOrderBaskets(seedMaxOrderId)
                : Map.of();

        int warmUsers = dataRepository.countWarmUsers(excludeSeed, seedMaxOrderId, seedMaxReviewId);

        HybridRecommendationModel model = HybridRecommendationModel.buildUnified(
                products,
                fallbackRealBaskets,
                productClusters,
                rulesSnapshot.rules(),
                rulesSnapshot.dataOrigin(),
                rulesSnapshot.transactionCount(),
                warmUsers,
                objectMapper
        );
        this.cachedModel = model;
        log.info("Đã đồng bộ mô hình {} ({} SP, {} cụm SP SPMF, {} luật SPMF [{}], alpha={}, {} ms)",
                HybridRecommendationModel.MODEL_NAME,
                model.getIndexedProductCount(),
                model.getActiveProductClusterCount(),
                model.getActiveMiningRuleCount(),
                model.getMiningRuleOrigin(),
                model.getAdaptiveMiningAlpha(),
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
                .activeProductClusters(model.getActiveProductClusterCount())
                .activeMiningRules(model.getActiveMiningRuleCount())
                .miningRuleOrigin(model.getMiningRuleOrigin())
                .adaptiveMiningAlpha(model.getAdaptiveMiningAlpha())
                .excludeSeedOrders(recommendationProperties.isExcludeSeedOrders())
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
