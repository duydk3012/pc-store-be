package com.datn.pc_store.modules.recommendation.engine;

import com.datn.pc_store.modules.recommendation.dto.RecommendedProductResponse;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.text.Normalizer;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Mô hình gợi ý Hybrid đơn giản (Pure Java, bất biến, chạy trong bộ nhớ):
 * 1. Content-Based TF-IDF + Structured Hardware Spec Cosine Similarity + Log-Price Kernel
 * 2. Co-Purchase Cosine Similarity (từ lịch sử đơn hàng hoàn tất) + Luật tương thích phần cứng PC
 * 3. Personalized User-Profile Vector (từ lịch sử mua, giỏ hàng, yêu thích, đánh giá)
 * 4. Cold-Start Fallback bằng Bayesian Average Rating + Sold Count Trending
 */
public class HybridRecommendationModel {

    public static final String MODEL_NAME = "Hybrid Content-Based TF-IDF + Co-Purchase Cosine Model";

    private static final double BAYESIAN_PRIOR_M = 3.0;
    private static final double DEFAULT_GLOBAL_RATING = 4.2;
    private static final double LOG_PRICE_SIGMA = 0.55;

    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9_+]+");
    private static final Pattern DIACRITICS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");

    private static final Set<String> STOP_WORDS = Set.of(
            "laptop", "may", "tinh", "san", "pham", "chinh", "hang", "cho", "voi",
            "va", "cua", "the", "with", "for", "and", "from", "gen", "win", "win11",
            "home", "inch", "graph", "graphics", "card", "man", "hinh", "o", "cung",
            "bo", "nho", "vo", "tan", "nhiet", "nguon", "ban", "phim", "chuot", "tai", "nghe"
    );

    private static final Map<String, List<String>> COMPANION_CATEGORIES = Map.ofEntries(
            Map.entry("CPU", List.of("MAINBOARD", "RAM", "COOLER", "SSD", "GPU")),
            Map.entry("MAINBOARD", List.of("CPU", "RAM", "SSD", "CASE", "PSU")),
            Map.entry("RAM", List.of("MAINBOARD", "CPU", "SSD")),
            Map.entry("SSD", List.of("RAM", "MAINBOARD", "CASE", "MOUSE")),
            Map.entry("GPU", List.of("PSU", "MONITOR", "CPU", "CASE", "SSD")),
            Map.entry("PSU", List.of("GPU", "CASE", "MAINBOARD")),
            Map.entry("CASE", List.of("PSU", "COOLER", "MAINBOARD", "GPU")),
            Map.entry("COOLER", List.of("CPU", "CASE", "MAINBOARD")),
            Map.entry("LAPTOP", List.of("MOUSE", "HEADPHONES", "KEYBOARD", "MONITOR")),
            Map.entry("MONITOR", List.of("KEYBOARD", "MOUSE", "HEADPHONES", "GPU")),
            Map.entry("KEYBOARD", List.of("MOUSE", "HEADPHONES", "MONITOR")),
            Map.entry("MOUSE", List.of("KEYBOARD", "HEADPHONES", "MONITOR")),
            Map.entry("HEADPHONES", List.of("MOUSE", "KEYBOARD", "MONITOR")),
            Map.entry("PC_BUNDLE", List.of("MONITOR", "KEYBOARD", "MOUSE", "HEADPHONES"))
    );

    private final Map<Long, ProductFeatureRecord> productsById;
    private final Map<Long, Map<String, Object>> parsedSpecsById;
    private final Map<Long, String> categoryTypeById;
    private final Map<Long, Map<String, Double>> tfidfVectors;
    private final Map<Long, Map<Long, Integer>> coPurchaseCounts;
    private final Map<Long, Integer> productOrderFrequency;
    private final Map<Long, Double> popularityScores;

    private final int vocabularySize;
    private final int coPurchasePairCount;
    private final int warmUserCount;
    private final Instant builtAt;
    private final long buildTimeMs;

    private HybridRecommendationModel(
            Map<Long, ProductFeatureRecord> productsById,
            Map<Long, Map<String, Object>> parsedSpecsById,
            Map<Long, String> categoryTypeById,
            Map<Long, Map<String, Double>> tfidfVectors,
            Map<Long, Map<Long, Integer>> coPurchaseCounts,
            Map<Long, Integer> productOrderFrequency,
            Map<Long, Double> popularityScores,
            int vocabularySize,
            int coPurchasePairCount,
            int warmUserCount,
            Instant builtAt,
            long buildTimeMs
    ) {
        this.productsById = productsById;
        this.parsedSpecsById = parsedSpecsById;
        this.categoryTypeById = categoryTypeById;
        this.tfidfVectors = tfidfVectors;
        this.coPurchaseCounts = coPurchaseCounts;
        this.productOrderFrequency = productOrderFrequency;
        this.popularityScores = popularityScores;
        this.vocabularySize = vocabularySize;
        this.coPurchasePairCount = coPurchasePairCount;
        this.warmUserCount = warmUserCount;
        this.builtAt = builtAt;
        this.buildTimeMs = buildTimeMs;
    }

    /**
     * Xây dựng chỉ mục mô hình từ snapshot sản phẩm và lịch sử đơn hàng hoàn tất.
     */
    public static HybridRecommendationModel build(
            List<ProductFeatureRecord> products,
            Map<Long, Set<Long>> completedOrderBaskets,
            int warmUserCount,
            ObjectMapper objectMapper
    ) {
        long startNs = System.nanoTime();
        Map<Long, ProductFeatureRecord> productsById = new LinkedHashMap<>();
        Map<Long, Map<String, Object>> parsedSpecsById = new HashMap<>();
        Map<Long, String> categoryTypeById = new HashMap<>();

        // 1. Parse JSON specification & trích xuất term frequency cho từng sản phẩm
        Map<Long, Map<String, Double>> rawTermCounts = new HashMap<>();
        Map<String, Integer> documentFrequency = new HashMap<>();

        double ratingSum = 0.0;
        int ratingProductCount = 0;
        int maxSold = 1;

        for (ProductFeatureRecord p : products) {
            productsById.put(p.id(), p);
            Map<String, Object> spec = parseSpecJson(p.specificationJson(), objectMapper);
            parsedSpecsById.put(p.id(), spec);
            String catType = resolveCategoryType(p, spec);
            categoryTypeById.put(p.id(), catType);

            Map<String, Double> tfMap = extractWeightedTerms(p, spec, catType);
            rawTermCounts.put(p.id(), tfMap);
            for (String term : tfMap.keySet()) {
                documentFrequency.merge(term, 1, Integer::sum);
            }

            if (p.reviewCount() > 0 && p.averageRating() > 0) {
                ratingSum += p.averageRating();
                ratingProductCount++;
            }
            if (p.soldCount() > maxSold) {
                maxSold = p.soldCount();
            }
        }

        // 2. Tính TF-IDF & chuẩn hóa L2 vector
        int totalDocs = Math.max(1, products.size());
        Map<String, Double> idfMap = new HashMap<>(documentFrequency.size());
        for (Map.Entry<String, Integer> entry : documentFrequency.entrySet()) {
            double idf = Math.log((totalDocs + 1.0) / (entry.getValue() + 1.0)) + 1.0;
            idfMap.put(entry.getKey(), idf);
        }

        Map<Long, Map<String, Double>> tfidfVectors = new HashMap<>(products.size());
        for (Map.Entry<Long, Map<String, Double>> entry : rawTermCounts.entrySet()) {
            Map<String, Double> weighted = new HashMap<>();
            for (Map.Entry<String, Double> tEntry : entry.getValue().entrySet()) {
                double tf = 1.0 + Math.log(tEntry.getValue());
                double idf = idfMap.getOrDefault(tEntry.getKey(), 1.0);
                weighted.put(tEntry.getKey(), tf * idf);
            }
            tfidfVectors.put(entry.getKey(), normalizeL2(weighted));
        }

        // 3. Xây dựng ma trận đồng xuất hiện (Co-Purchase) từ các đơn hàng hoàn tất
        Map<Long, Map<Long, Integer>> coPurchaseCounts = new HashMap<>();
        Map<Long, Integer> productOrderFrequency = new HashMap<>();
        int uniquePairCount = 0;

        if (completedOrderBaskets != null) {
            for (Set<Long> basket : completedOrderBaskets.values()) {
                if (basket == null || basket.isEmpty()) {
                    continue;
                }
                List<Long> validIds = basket.stream()
                        .filter(productsById::containsKey)
                        .distinct()
                        .toList();
                for (Long pid : validIds) {
                    productOrderFrequency.merge(pid, 1, Integer::sum);
                }
                for (int i = 0; i < validIds.size(); i++) {
                    Long a = validIds.get(i);
                    for (int j = i + 1; j < validIds.size(); j++) {
                        Long b = validIds.get(j);
                        Integer prev = coPurchaseCounts
                                .computeIfAbsent(a, k -> new HashMap<>())
                                .merge(b, 1, Integer::sum);
                        coPurchaseCounts
                                .computeIfAbsent(b, k -> new HashMap<>())
                                .merge(a, 1, Integer::sum);
                        if (prev != null && prev == 1) {
                            uniquePairCount++;
                        }
                    }
                }
            }
        }

        // 4. Tính điểm phổ biến Bayesian Rating + Log(SoldCount)
        double globalAvgRating = ratingProductCount > 0 ? (ratingSum / ratingProductCount) : DEFAULT_GLOBAL_RATING;
        double logMaxSold = Math.log(1.0 + maxSold);
        Map<Long, Double> popularityScores = new HashMap<>(products.size());
        for (ProductFeatureRecord p : products) {
            double bayesRating = (BAYESIAN_PRIOR_M * globalAvgRating + p.averageRating() * p.reviewCount())
                    / (BAYESIAN_PRIOR_M + p.reviewCount());
            double ratingNorm = Math.min(1.0, bayesRating / 5.0);
            double soldNorm = logMaxSold > 0 ? (Math.log(1.0 + p.soldCount()) / logMaxSold) : 0.0;
            double pop = 0.50 * ratingNorm + 0.50 * soldNorm;
            popularityScores.put(p.id(), pop);
        }

        long buildTimeMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
        return new HybridRecommendationModel(
                Collections.unmodifiableMap(productsById),
                Collections.unmodifiableMap(parsedSpecsById),
                Collections.unmodifiableMap(categoryTypeById),
                Collections.unmodifiableMap(tfidfVectors),
                coPurchaseCounts,
                productOrderFrequency,
                Collections.unmodifiableMap(popularityScores),
                idfMap.size(),
                uniquePairCount,
                warmUserCount,
                Instant.now(),
                buildTimeMs
        );
    }

    public boolean containsProduct(Long productId) {
        return productsById.containsKey(productId);
    }

    public int getIndexedProductCount() {
        return productsById.size();
    }

    public int getInStockProductCount() {
        int count = 0;
        for (ProductFeatureRecord p : productsById.values()) {
            if (p.availableStock() > 0) {
                count++;
            }
        }
        return count;
    }

    public int getVocabularySize() {
        return vocabularySize;
    }

    public int getCoPurchasePairCount() {
        return coPurchasePairCount;
    }

    public int getWarmUserCount() {
        return warmUserCount;
    }

    public Instant getBuiltAt() {
        return builtAt;
    }

    public long getBuildTimeMs() {
        return buildTimeMs;
    }

    /**
     * 1. Gợi ý sản phẩm tương tự (Content-Based TF-IDF Cosine + Log-Price Proximity).
     * Xử lý mượt cả sản phẩm Cold-Start (chưa có đơn hàng).
     */
    public List<RecommendedProductResponse> recommendSimilar(Long sourceProductId, int limit) {
        ProductFeatureRecord source = productsById.get(sourceProductId);
        if (source == null || limit <= 0) {
            return List.of();
        }
        Map<String, Double> sourceVec = tfidfVectors.getOrDefault(sourceProductId, Map.of());
        String sourceCatType = categoryTypeById.getOrDefault(sourceProductId, "OTHER");

        List<ScoredCandidate> samePrimary = new ArrayList<>();
        List<ScoredCandidate> sameParent = new ArrayList<>();

        for (ProductFeatureRecord cand : productsById.values()) {
            if (cand.id().equals(sourceProductId) || cand.availableStock() <= 0) {
                continue;
            }
            boolean matchPrimary = Objects.equals(cand.primaryCategoryId(), source.primaryCategoryId());
            boolean matchParent = !matchPrimary
                    && source.parentCategoryId() != null
                    && Objects.equals(cand.parentCategoryId(), source.parentCategoryId());

            if (!matchPrimary && !matchParent) {
                continue;
            }

            double contentSim = cosineSimilarity(sourceVec, tfidfVectors.getOrDefault(cand.id(), Map.of()));
            double priceSim = priceProximity(source.price(), cand.price());
            double pop = popularityScores.getOrDefault(cand.id(), 0.0);
            double score = 0.72 * contentSim + 0.23 * priceSim + 0.05 * pop;

            String reason = buildSimilarReason(source, cand, sourceCatType, priceSim);
            ScoredCandidate sc = new ScoredCandidate(cand, score, "CONTENT_SIMILARITY", reason);
            if (matchPrimary) {
                samePrimary.add(sc);
            } else {
                sameParent.add(sc);
            }
        }

        samePrimary.sort(Comparator.comparingDouble(ScoredCandidate::score).reversed());
        sameParent.sort(Comparator.comparingDouble(ScoredCandidate::score).reversed());

        List<ScoredCandidate> merged = new ArrayList<>(limit);
        for (ScoredCandidate sc : samePrimary) {
            if (merged.size() >= limit) {
                break;
            }
            merged.add(sc);
        }
        for (ScoredCandidate sc : sameParent) {
            if (merged.size() >= limit) {
                break;
            }
            merged.add(sc);
        }

        return merged.stream().map(this::toResponse).toList();
    }

    /**
     * 2. Gợi ý sản phẩm thường mua cùng & tương thích cấu hình (Cross-Sell + Hardware Compatibility).
     */
    public List<RecommendedProductResponse> recommendBoughtTogether(Long sourceProductId, int limit) {
        ProductFeatureRecord source = productsById.get(sourceProductId);
        if (source == null || limit <= 0) {
            return List.of();
        }

        String sourceCatType = categoryTypeById.getOrDefault(sourceProductId, "OTHER");
        Map<String, Object> sourceSpec = parsedSpecsById.getOrDefault(sourceProductId, Map.of());
        List<String> companionTypes = COMPANION_CATEGORIES.getOrDefault(sourceCatType, List.of());

        Map<Long, Integer> coMap = coPurchaseCounts.getOrDefault(sourceProductId, Map.of());
        int sourceOrders = productOrderFrequency.getOrDefault(sourceProductId, 0);

        List<ScoredCandidate> candidates = new ArrayList<>();
        for (ProductFeatureRecord cand : productsById.values()) {
            if (cand.id().equals(sourceProductId) || cand.availableStock() <= 0) {
                continue;
            }
            // Cross-sell: chỉ gợi ý khác danh mục chính
            if (Objects.equals(cand.primaryCategoryId(), source.primaryCategoryId())) {
                continue;
            }

            String candCatType = categoryTypeById.getOrDefault(cand.id(), "OTHER");
            Map<String, Object> candSpec = parsedSpecsById.getOrDefault(cand.id(), Map.of());

            // Lọc cứng không tương thích phần cứng (Socket, DDR4/DDR5, Công suất PSU)
            CompatibilityCheck compat = checkHardwareCompatibility(sourceCatType, sourceSpec, candCatType, candSpec);
            if (!compat.compatible()) {
                continue;
            }

            int coCount = coMap.getOrDefault(cand.id(), 0);
            int candOrders = productOrderFrequency.getOrDefault(cand.id(), 0);
            double coSim = (coCount > 0 && sourceOrders > 0 && candOrders > 0)
                    ? coCount / Math.sqrt((double) sourceOrders * candOrders)
                    : 0.0;

            boolean isCompanion = companionTypes.contains(candCatType);
            if (coCount == 0 && !isCompanion) {
                continue;
            }

            double companionScore = isCompanion ? 1.0 : 0.0;
            double compatBonus = compat.verifiedHardwareMatch() ? 1.0 : 0.0;
            double pop = popularityScores.getOrDefault(cand.id(), 0.0);

            double score = 0.52 * coSim + 0.23 * companionScore + 0.15 * compatBonus + 0.10 * pop;

            String strategy = coCount > 0 ? "CO_PURCHASE_COMPATIBLE" : "HARDWARE_COMPANION";
            String reason = buildCrossSellReason(coCount, compat.detail(), source.primaryCategoryName(), cand.primaryCategoryName());
            candidates.add(new ScoredCandidate(cand, score, strategy, reason));
        }

        candidates.sort(Comparator.comparingDouble(ScoredCandidate::score).reversed());

        // Đảm bảo đa dạng danh mục mua kèm (mỗi danh mục tối đa 2 sản phẩm để gợi ý đủ bộ linh kiện/phụ kiện)
        int maxPerCat = limit <= 4 ? 1 : 2;
        return applyCategoryDiversity(candidates, limit, maxPerCat).stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * 3. Gợi ý cá nhân hóa cho người dùng (User Profile Vector + Co-Purchase Affinity + Popularity).
     * Tự động fallback sang Cold-Start Trending nếu user chưa có tương tác nào.
     */
    public List<RecommendedProductResponse> recommendForUser(
            Map<Long, Double> userInteractionWeights,
            Set<Long> purchasedProductIds,
            int limit
    ) {
        if (limit <= 0) {
            return List.of();
        }
        if (userInteractionWeights == null || userInteractionWeights.isEmpty()) {
            return recommendTrending(limit, null, "COLD_START_TRENDING");
        }

        // Xây dựng vector sở thích người dùng u = normalize(sum(w_i * v_i))
        Map<String, Double> profileAccumulator = new HashMap<>();
        List<Long> interactedIds = new ArrayList<>();
        for (Map.Entry<Long, Double> entry : userInteractionWeights.entrySet()) {
            Long pid = entry.getKey();
            double weight = entry.getValue();
            Map<String, Double> vec = tfidfVectors.get(pid);
            if (vec == null || vec.isEmpty() || weight <= 0) {
                continue;
            }
            interactedIds.add(pid);
            for (Map.Entry<String, Double> term : vec.entrySet()) {
                profileAccumulator.merge(term.getKey(), term.getValue() * weight, Double::sum);
            }
        }

        if (profileAccumulator.isEmpty()) {
            return recommendTrending(limit, null, "COLD_START_TRENDING");
        }

        Map<String, Double> userProfileVec = normalizeL2(profileAccumulator);
        Set<Long> excluded = purchasedProductIds != null ? purchasedProductIds : Set.of();

        List<ScoredCandidate> candidates = new ArrayList<>();
        for (ProductFeatureRecord cand : productsById.values()) {
            if (cand.availableStock() <= 0 || excluded.contains(cand.id())) {
                continue;
            }

            double profileSim = cosineSimilarity(userProfileVec, tfidfVectors.getOrDefault(cand.id(), Map.of()));
            double coAffinity = computeMaxCoPurchaseAffinity(interactedIds, cand.id());
            double pop = popularityScores.getOrDefault(cand.id(), 0.0);

            double score = 0.58 * profileSim + 0.27 * coAffinity + 0.15 * pop;
            String reason;
            if (coAffinity >= 0.25 && profileSim >= 0.20) {
                reason = "Phù hợp gu mua sắm & thường mua cùng sản phẩm bạn quan tâm";
            } else if (coAffinity >= 0.25) {
                reason = "Thường được mua kèm với các sản phẩm bạn đã xem/mua";
            } else {
                reason = "Tương đồng với lịch sử mua sắm & danh sách yêu thích của bạn";
            }

            candidates.add(new ScoredCandidate(cand, score, "PERSONALIZED_HYBRID", reason));
        }

        candidates.sort(Comparator.comparingDouble(ScoredCandidate::score).reversed());
        int maxPerCat = limit <= 8 ? 2 : 3;
        return applyCategoryDiversity(candidates, limit, maxPerCat).stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * 4. Gợi ý sản phẩm nổi bật / bán chạy (Bayesian Rating + Sold Count).
     */
    public List<RecommendedProductResponse> recommendTrending(int limit, Long categoryId, String strategyOverride) {
        if (limit <= 0) {
            return List.of();
        }
        String strategy = strategyOverride != null ? strategyOverride : "TRENDING_POPULAR";

        List<ScoredCandidate> candidates = new ArrayList<>();
        for (ProductFeatureRecord p : productsById.values()) {
            if (p.availableStock() <= 0) {
                continue;
            }
            if (categoryId != null && !p.allCategoryIds().contains(categoryId)) {
                continue;
            }
            double score = popularityScores.getOrDefault(p.id(), 0.0);
            String reason;
            if (p.soldCount() > 0 && p.reviewCount() > 0) {
                reason = String.format(Locale.US, "Bán chạy (%d đã bán • %.1f★ từ %d đánh giá)",
                        p.soldCount(), p.averageRating(), p.reviewCount());
            } else if (p.soldCount() > 0) {
                reason = String.format("Sản phẩm bán chạy (%d đã bán)", p.soldCount());
            } else {
                reason = "Sản phẩm nổi bật sẵn hàng tại PC Store";
            }
            candidates.add(new ScoredCandidate(p, score, strategy, reason));
        }

        candidates.sort(Comparator.comparingDouble(ScoredCandidate::score).reversed()
                .thenComparingInt(c -> -c.product().soldCount()));

        if (categoryId != null) {
            return candidates.stream().limit(limit).map(this::toResponse).toList();
        }
        int maxPerCat = limit <= 8 ? 2 : 3;
        return applyCategoryDiversity(candidates, limit, maxPerCat).stream()
                .map(this::toResponse)
                .toList();
    }

    // =========================================================================
    // CÁC HÀM TOÁN HỌC, TRÍCH XUẤT ĐẶC TRƯNG & KIỂM TRA TƯƠNG THÍCH PHẦN CỨNG
    // =========================================================================

    private double computeMaxCoPurchaseAffinity(List<Long> interactedIds, Long candidateId) {
        int candOrders = productOrderFrequency.getOrDefault(candidateId, 0);
        if (candOrders <= 0) {
            return 0.0;
        }
        double best = 0.0;
        for (Long srcId : interactedIds) {
            if (srcId.equals(candidateId)) {
                continue;
            }
            int coCount = coPurchaseCounts.getOrDefault(srcId, Map.of()).getOrDefault(candidateId, 0);
            if (coCount <= 0) {
                continue;
            }
            int srcOrders = productOrderFrequency.getOrDefault(srcId, 0);
            if (srcOrders > 0) {
                double sim = coCount / Math.sqrt((double) srcOrders * candOrders);
                if (sim > best) {
                    best = sim;
                }
            }
        }
        return best;
    }

    private static CompatibilityCheck checkHardwareCompatibility(
            String srcType, Map<String, Object> srcSpec,
            String candType, Map<String, Object> candSpec
    ) {
        // CPU <-> MAINBOARD: bắt buộc khớp socket
        if (("CPU".equals(srcType) && "MAINBOARD".equals(candType))
                || ("MAINBOARD".equals(srcType) && "CPU".equals(candType))) {
            String s1 = strVal(srcSpec, "socket");
            String s2 = strVal(candSpec, "socket");
            if (s1 != null && s2 != null) {
                if (!s1.equalsIgnoreCase(s2)) {
                    return CompatibilityCheck.incompatible();
                }
                return CompatibilityCheck.verified("Tương thích Socket " + s1.toUpperCase(Locale.ROOT));
            }
        }

        // MAINBOARD <-> RAM: bắt buộc khớp DDR4 / DDR5
        if (("MAINBOARD".equals(srcType) && "RAM".equals(candType))
                || ("RAM".equals(srcType) && "MAINBOARD".equals(candType))) {
            String r1 = strVal(srcSpec, "ram_type");
            String r2 = strVal(candSpec, "ram_type");
            if (r1 != null && r2 != null) {
                if (!r1.equalsIgnoreCase(r2)) {
                    return CompatibilityCheck.incompatible();
                }
                return CompatibilityCheck.verified("Chuẩn bộ nhớ " + r1.toUpperCase(Locale.ROOT));
            }
        }

        // CPU <-> RAM: kiểm tra DDR4 / DDR5 hỗ trợ (hỗ trợ cả chuỗi "DDR5/DDR4")
        if (("CPU".equals(srcType) && "RAM".equals(candType))
                || ("RAM".equals(srcType) && "CPU".equals(candType))) {
            String cpuRam = "CPU".equals(srcType) ? strVal(srcSpec, "ram_type") : strVal(candSpec, "ram_type");
            String memRam = "RAM".equals(srcType) ? strVal(srcSpec, "ram_type") : strVal(candSpec, "ram_type");
            if (cpuRam != null && memRam != null) {
                if (!cpuRam.toUpperCase(Locale.ROOT).contains(memRam.toUpperCase(Locale.ROOT))) {
                    return CompatibilityCheck.incompatible();
                }
                return CompatibilityCheck.verified("Hỗ trợ RAM " + memRam.toUpperCase(Locale.ROOT));
            }
        }

        // GPU <-> PSU: công suất nguồn phải >= công suất khuyến nghị của card đồ họa
        if (("GPU".equals(srcType) && "PSU".equals(candType))
                || ("PSU".equals(srcType) && "GPU".equals(candType))) {
            Integer recW = "GPU".equals(srcType) ? intVal(srcSpec, "recommended_psu_w") : intVal(candSpec, "recommended_psu_w");
            Integer psuW = "PSU".equals(srcType) ? intVal(srcSpec, "wattage") : intVal(candSpec, "wattage");
            if (recW != null && psuW != null) {
                if (psuW < recW) {
                    return CompatibilityCheck.incompatible();
                }
                return CompatibilityCheck.verified("Công suất nguồn " + psuW + "W đạt chuẩn >= " + recW + "W");
            }
        }

        return CompatibilityCheck.neutral();
    }

    private static Map<String, Object> parseSpecJson(String specJson, ObjectMapper objectMapper) {
        if (specJson == null || specJson.isBlank() || objectMapper == null) {
            return Map.of();
        }
        String trimmed = specJson.trim();
        if (!trimmed.startsWith("{")) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(trimmed, new TypeReference<>() {});
        } catch (Exception ignored) {
            return Map.of();
        }
    }

    private static String resolveCategoryType(ProductFeatureRecord p, Map<String, Object> spec) {
        String fromJson = strVal(spec, "category_type");
        if (fromJson != null) {
            return fromJson.toUpperCase(Locale.ROOT);
        }
        if (p.primaryCategoryId() == null) {
            return "OTHER";
        }
        return switch (p.primaryCategoryId().intValue()) {
            case 10002 -> "CPU";
            case 10003 -> "MAINBOARD";
            case 10004 -> "RAM";
            case 10005 -> "SSD";
            case 10006 -> "GPU";
            case 10009 -> "PC_BUNDLE";
            case 10010 -> "MONITOR";
            case 30001 -> "PSU";
            case 30002 -> "CASE";
            case 30003 -> "COOLER";
            case 30004 -> "KEYBOARD";
            case 30005 -> "MOUSE";
            case 30006 -> "HEADPHONES";
            case 30007, 30008, 10008 -> "LAPTOP";
            default -> "OTHER";
        };
    }

    private static Map<String, Double> extractWeightedTerms(
            ProductFeatureRecord p,
            Map<String, Object> spec,
            String catType
    ) {
        Map<String, Double> counts = new HashMap<>();

        // Đặc trưng cấu trúc (trọng số cao hơn từ khóa văn bản tự do)
        addTerm(counts, "cat:" + catType.toLowerCase(Locale.ROOT), 3.0);
        if (p.brandName() != null && !p.brandName().isBlank()) {
            addTerm(counts, "brand:" + normalizeToken(p.brandName()), 2.2);
        }
        if (p.primaryCategoryName() != null && !p.primaryCategoryName().isBlank()) {
            addTerm(counts, "catname:" + normalizeToken(p.primaryCategoryName()), 2.0);
        }

        // Trích xuất thuộc tính phần cứng chuẩn từ JSON specification
        addSpecToken(counts, spec, "segment", 3.0);
        addSpecToken(counts, spec, "socket", 3.5);
        addSpecToken(counts, spec, "ram_type", 3.0);
        addSpecToken(counts, spec, "cpu_brand", 2.0);
        addSpecToken(counts, spec, "cpu_tier", 2.5);
        addSpecToken(counts, spec, "gpu_brand", 1.8);
        addSpecToken(counts, spec, "gpu_type", 2.5);
        addSpecToken(counts, spec, "chipset", 3.2);
        addSpecToken(counts, spec, "panel_type", 2.5);
        addSpecToken(counts, spec, "form_factor", 2.0);
        addSpecToken(counts, spec, "interface", 1.8);
        addSpecToken(counts, spec, "cooler_type", 2.2);
        addSpecToken(counts, spec, "switches", 2.2);
        addSpecToken(counts, spec, "connection_type", 2.0);
        addSpecToken(counts, spec, "efficiency", 1.8);
        addSpecToken(counts, spec, "os", 1.8);

        // Gom nhóm thông số số học thành các bucket đặc trưng
        Integer ramGb = intVal(spec, "ram_gb");
        if (ramGb != null) {
            addTerm(counts, "spec_ram:" + ramGb + "gb", 2.0);
        }
        Integer capGb = intVal(spec, "capacity_gb");
        if (capGb != null) {
            addTerm(counts, "spec_cap:" + capGb + "gb", 2.0);
        }
        Integer vramGb = intVal(spec, "vram_gb");
        if (vramGb != null) {
            addTerm(counts, "spec_vram:" + vramGb + "gb", 2.5);
        }
        Integer watt = intVal(spec, "wattage");
        if (watt != null) {
            int bucket = (watt / 100) * 100;
            addTerm(counts, "spec_psu:" + bucket + "w", 2.2);
        }
        Integer hz = intVal(spec, "refresh_rate_hz");
        if (hz != null) {
            String hzBucket = hz >= 240 ? "240hz_plus" : (hz >= 144 ? "144hz_gaming" : "standard_hz");
            addTerm(counts, "spec_hz:" + hzBucket, 2.5);
        }

        // Token văn bản từ tên sản phẩm
        if (p.name() != null) {
            for (String token : tokenizeText(p.name())) {
                addTerm(counts, "txt:" + token, 1.0);
            }
        }

        return counts;
    }

    private static void addSpecToken(Map<String, Double> counts, Map<String, Object> spec, String key, double weight) {
        String val = strVal(spec, key);
        if (val != null) {
            String norm = normalizeToken(val);
            if (!norm.isEmpty()) {
                addTerm(counts, key + ":" + norm, weight);
            }
            // Đồng thời tách các token con cho các cụm như "GeForce RTX 4070 Ti"
            for (String sub : tokenizeText(val)) {
                addTerm(counts, key + "_tok:" + sub, weight * 0.5);
            }
        }
    }

    private static void addTerm(Map<String, Double> counts, String term, double weight) {
        if (term != null && !term.isBlank() && weight > 0) {
            counts.merge(term, weight, Double::sum);
        }
    }

    private static List<String> tokenizeText(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        String ascii = stripDiacritics(raw).toLowerCase(Locale.ROOT);
        String[] parts = NON_ALNUM.split(ascii);
        List<String> out = new ArrayList<>(parts.length);
        for (String part : parts) {
            if (part.length() >= 2 && !STOP_WORDS.contains(part)) {
                out.add(part);
            }
        }
        return out;
    }

    private static String normalizeToken(String raw) {
        String ascii = stripDiacritics(raw).toLowerCase(Locale.ROOT);
        return NON_ALNUM.matcher(ascii).replaceAll("_").replaceAll("^_+|_+$", "");
    }

    private static String stripDiacritics(String input) {
        String replaced = input.replace('đ', 'd').replace('Đ', 'D');
        String normalized = Normalizer.normalize(replaced, Normalizer.Form.NFD);
        return DIACRITICS.matcher(normalized).replaceAll("");
    }

    private static Map<String, Double> normalizeL2(Map<String, Double> vector) {
        double sumSq = 0.0;
        for (double v : vector.values()) {
            sumSq += v * v;
        }
        if (sumSq <= 0.0) {
            return Map.of();
        }
        double norm = Math.sqrt(sumSq);
        Map<String, Double> normalized = new HashMap<>(vector.size());
        for (Map.Entry<String, Double> e : vector.entrySet()) {
            normalized.put(e.getKey(), e.getValue() / norm);
        }
        return normalized;
    }

    private static double cosineSimilarity(Map<String, Double> a, Map<String, Double> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0.0;
        }
        Map<String, Double> smaller = a.size() <= b.size() ? a : b;
        Map<String, Double> larger = a.size() <= b.size() ? b : a;
        double dot = 0.0;
        for (Map.Entry<String, Double> e : smaller.entrySet()) {
            Double bv = larger.get(e.getKey());
            if (bv != null) {
                dot += e.getValue() * bv;
            }
        }
        return Math.max(0.0, Math.min(1.0, dot));
    }

    private static double priceProximity(Long priceA, Long priceB) {
        if (priceA == null || priceB == null || priceA <= 0 || priceB <= 0) {
            return 0.5;
        }
        double diff = Math.log(priceA) - Math.log(priceB);
        return Math.exp(-(diff * diff) / (2.0 * LOG_PRICE_SIGMA * LOG_PRICE_SIGMA));
    }

    private static List<ScoredCandidate> applyCategoryDiversity(
            List<ScoredCandidate> sorted,
            int limit,
            int maxPerCategory
    ) {
        List<ScoredCandidate> result = new ArrayList<>(limit);
        List<ScoredCandidate> overflow = new ArrayList<>();
        Map<Long, Integer> countByCat = new HashMap<>();

        for (ScoredCandidate sc : sorted) {
            if (result.size() >= limit) {
                break;
            }
            Long catId = sc.product().primaryCategoryId() != null ? sc.product().primaryCategoryId() : -1L;
            int current = countByCat.getOrDefault(catId, 0);
            if (current < maxPerCategory) {
                result.add(sc);
                countByCat.put(catId, current + 1);
            } else {
                overflow.add(sc);
            }
        }
        for (ScoredCandidate sc : overflow) {
            if (result.size() >= limit) {
                break;
            }
            result.add(sc);
        }
        return result;
    }

    private String buildSimilarReason(
            ProductFeatureRecord source,
            ProductFeatureRecord cand,
            String catType,
            double priceSim
    ) {
        if (Objects.equals(source.brandId(), cand.brandId()) && priceSim >= 0.75) {
            return "Cùng thương hiệu " + cand.brandName() + ", tương đồng cấu hình & phân khúc giá";
        }
        if ("CPU".equals(catType) || "MAINBOARD".equals(catType)) {
            String s1 = strVal(parsedSpecsById.getOrDefault(source.id(), Map.of()), "socket");
            String s2 = strVal(parsedSpecsById.getOrDefault(cand.id(), Map.of()), "socket");
            if (s1 != null && s1.equalsIgnoreCase(s2)) {
                return "Cùng chuẩn Socket " + s1.toUpperCase(Locale.ROOT) + " & tương đồng hiệu năng";
            }
        }
        if (priceSim >= 0.80) {
            return "Tương đồng thông số kỹ thuật & cùng tầm giá";
        }
        return "Tương đồng thông số cấu hình trong nhóm " + (cand.primaryCategoryName() != null ? cand.primaryCategoryName() : "sản phẩm");
    }

    private static String buildCrossSellReason(
            int coCount,
            String compatDetail,
            String srcCatName,
            String candCatName
    ) {
        if (coCount > 0 && compatDetail != null) {
            return String.format("Thường mua cùng (%d đơn) • %s", coCount, compatDetail);
        }
        if (coCount > 0) {
            return String.format("Khách hàng thường mua kèm (%d đơn hàng)", coCount);
        }
        if (compatDetail != null) {
            return "Linh kiện phối ghép tương thích • " + compatDetail;
        }
        return "Gợi ý mua kèm " + (candCatName != null ? candCatName : "phụ kiện")
                + " cho " + (srcCatName != null ? srcCatName : "sản phẩm này");
    }

    private RecommendedProductResponse toResponse(ScoredCandidate sc) {
        ProductFeatureRecord p = sc.product();
        double roundedScore = Math.round(sc.score() * 10000.0) / 10000.0;
        double roundedRating = Math.round(p.averageRating() * 100.0) / 100.0;
        return RecommendedProductResponse.builder()
                .id(p.id())
                .name(p.name())
                .code(p.code())
                .slug(p.slug())
                .price(p.price())
                .imageUrl(p.imageUrl())
                .brandId(p.brandId())
                .brandName(p.brandName())
                .primaryCategoryId(p.primaryCategoryId())
                .primaryCategoryName(p.primaryCategoryName())
                .productType(p.productType())
                .availableStock(p.availableStock())
                .averageRating(roundedRating)
                .reviewCount(p.reviewCount())
                .soldCount(p.soldCount())
                .score(roundedScore)
                .strategy(sc.strategy())
                .reason(sc.reason())
                .build();
    }

    private static String strVal(Map<String, Object> map, String key) {
        Object val = map.get(key);
        if (val == null) {
            return null;
        }
        String s = String.valueOf(val).trim();
        return s.isEmpty() || "null".equalsIgnoreCase(s) || "none".equalsIgnoreCase(s) ? null : s;
    }

    private static Integer intVal(Map<String, Object> map, String key) {
        Object val = map.get(key);
        if (val instanceof Number n) {
            return n.intValue();
        }
        if (val instanceof String s) {
            try {
                return (int) Double.parseDouble(s.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private record ScoredCandidate(
            ProductFeatureRecord product,
            double score,
            String strategy,
            String reason
    ) {
    }

    private record CompatibilityCheck(boolean compatible, boolean verifiedHardwareMatch, String detail) {
        static CompatibilityCheck incompatible() {
            return new CompatibilityCheck(false, false, null);
        }

        static CompatibilityCheck neutral() {
            return new CompatibilityCheck(true, false, null);
        }

        static CompatibilityCheck verified(String detail) {
            return new CompatibilityCheck(true, true, detail);
        }
    }
}
