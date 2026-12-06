package com.datn.pc_store.modules.recommendation.engine;

import com.datn.pc_store.common.util.HardwareSpecParser;
import com.datn.pc_store.common.util.HardwareSpecParser.ParsedSpec;
import com.datn.pc_store.modules.recommendation.dto.RecommendedProductResponse;
import com.fasterxml.jackson.databind.ObjectMapper;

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
 * Mô hình gợi ý Hybrid đồng nhất với tầng SPMF Data Mining (Pure Java, bất biến, chạy trong bộ nhớ):
 * 1. Content-Based TF-IDF + HardwareSpecParser đa định dạng (Key:Value NguyenCongPC + JSON) + Cụm SP SPMF + Log-Price Kernel
 * 2. Knowledge-Based / Constraint-Based: 6 luật cứng tương thích phần cứng PC + Luật SPMF với trọng số thích nghi alpha
 * 3. Session / Cart Context (recommendForCart & recommendForUser)
 * 4. Bayesian Average Rating + Spec Score + Stock Depth cho Trending & Cold-Start Fallback
 */
public class HybridRecommendationModel {

    public static final String MODEL_NAME = "Unified Hybrid Content-Based TF-IDF + SPMF Mining Model";

    private static final double BAYESIAN_PRIOR_M = 3.0;
    private static final double DEFAULT_GLOBAL_RATING = 4.2;
    private static final double LOG_PRICE_SIGMA = 0.55;
    private static final long MIN_MEANINGFUL_PRICE_VND = 50_000L;

    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9_+]+");

    private static final Set<String> STOP_WORDS = Set.of(
            "laptop", "may", "tinh", "san", "pham", "chinh", "hang", "cho", "voi",
            "va", "cua", "the", "with", "for", "and", "from", "gen", "win", "win11",
            "home", "inch", "graph", "graphics", "card", "man", "hinh", "o", "cung",
            "bo", "nho", "vo", "tan", "nhiet", "nguon", "ban", "phim", "chuot", "tai", "nghe",
            "khong", "ho", "tro", "chuan", "loai", "tieu"
    );

    private static final Set<String> SKIPPED_RAW_ATTR_KEYS = Set.of(
            "thong so", "bao hanh", "mo ta khac", "ghi chu", "ap dung",
            "category_type", "rating_avg", "rating_count", "ten san pham"
    );

    private static final Map<String, List<String>> COMPANION_CATEGORIES = Map.ofEntries(
            Map.entry("CPU", List.of("MAINBOARD", "RAM", "COOLER", "SSD", "GPU")),
            Map.entry("MAINBOARD", List.of("CPU", "RAM", "SSD", "CASE", "PSU", "COOLER")),
            Map.entry("RAM", List.of("MAINBOARD", "CPU", "SSD")),
            Map.entry("SSD", List.of("RAM", "MAINBOARD", "CASE", "MOUSE")),
            Map.entry("HDD", List.of("RAM", "MAINBOARD", "CASE", "SSD")),
            Map.entry("GPU", List.of("PSU", "MONITOR", "CPU", "CASE", "SSD")),
            Map.entry("PSU", List.of("GPU", "CASE", "MAINBOARD")),
            Map.entry("CASE", List.of("PSU", "COOLER", "MAINBOARD", "GPU")),
            Map.entry("COOLER", List.of("CPU", "CASE", "MAINBOARD")),
            Map.entry("LAPTOP", List.of("MOUSE", "HEADPHONES", "KEYBOARD", "MONITOR")),
            Map.entry("MONITOR", List.of("KEYBOARD", "MOUSE", "HEADPHONES", "GPU")),
            Map.entry("KEYBOARD", List.of("MOUSE", "HEADPHONES", "MONITOR")),
            Map.entry("MOUSE", List.of("KEYBOARD", "HEADPHONES", "MONITOR")),
            Map.entry("HEADPHONES", List.of("MOUSE", "KEYBOARD", "MONITOR")),
            Map.entry("PC_BUNDLE", List.of("MONITOR", "KEYBOARD", "MOUSE", "HEADPHONES")),
            Map.entry("FURNITURE", List.of("MONITOR", "KEYBOARD", "MOUSE", "HEADPHONES", "PC_BUNDLE")),
            Map.entry("ACCESSORY", List.of("MOUSE", "KEYBOARD", "HEADPHONES", "MONITOR", "LAPTOP")),
            Map.entry("NETWORK", List.of("LAPTOP", "PC_BUNDLE", "MONITOR", "ACCESSORY")),
            Map.entry("OFFICE_DEVICE", List.of("LAPTOP", "PC_BUNDLE", "MONITOR", "KEYBOARD", "MOUSE")),
            Map.entry("SOFTWARE", List.of("LAPTOP", "PC_BUNDLE", "SSD", "RAM", "MOUSE"))
    );

    public record MinedAssociationSignal(
            List<Long> antecedentIds,
            List<Long> consequentIds,
            double support,
            double confidence,
            double lift,
            int occurrenceCount
    ) {
    }

    private final Map<Long, ProductFeatureRecord> productsById;
    private final Map<Long, ParsedSpec> parsedSpecsById;
    private final Map<Long, String> categoryTypeById;
    private final Map<Long, String> productClusterLabels;
    private final Map<Long, Map<String, Double>> tfidfVectors;
    private final Map<Long, Map<Long, PairSignal>> pairSignals;
    private final Map<Long, Double> popularityScores;

    private final int vocabularySize;
    private final int coPurchasePairCount;
    private final int activeMiningRuleCount;
    private final String miningRuleOrigin;
    private final double adaptiveMiningAlpha;
    private final int warmUserCount;
    private final Instant builtAt;
    private final long buildTimeMs;

    private HybridRecommendationModel(
            Map<Long, ProductFeatureRecord> productsById,
            Map<Long, ParsedSpec> parsedSpecsById,
            Map<Long, String> categoryTypeById,
            Map<Long, String> productClusterLabels,
            Map<Long, Map<String, Double>> tfidfVectors,
            Map<Long, Map<Long, PairSignal>> pairSignals,
            Map<Long, Double> popularityScores,
            int vocabularySize,
            int coPurchasePairCount,
            int activeMiningRuleCount,
            String miningRuleOrigin,
            double adaptiveMiningAlpha,
            int warmUserCount,
            Instant builtAt,
            long buildTimeMs
    ) {
        this.productsById = productsById;
        this.parsedSpecsById = parsedSpecsById;
        this.categoryTypeById = categoryTypeById;
        this.productClusterLabels = productClusterLabels;
        this.tfidfVectors = tfidfVectors;
        this.pairSignals = pairSignals;
        this.popularityScores = popularityScores;
        this.vocabularySize = vocabularySize;
        this.coPurchasePairCount = coPurchasePairCount;
        this.activeMiningRuleCount = activeMiningRuleCount;
        this.miningRuleOrigin = miningRuleOrigin;
        this.adaptiveMiningAlpha = adaptiveMiningAlpha;
        this.warmUserCount = warmUserCount;
        this.builtAt = builtAt;
        this.buildTimeMs = buildTimeMs;
    }

    /**
     * Overload tương thích ngược (dùng cho unit test thuần với giỏ đơn hàng trực tiếp).
     */
    public static HybridRecommendationModel build(
            List<ProductFeatureRecord> products,
            Map<Long, Set<Long>> completedOrderBaskets,
            int warmUserCount,
            ObjectMapper objectMapper
    ) {
        return buildUnified(
                products,
                completedOrderBaskets,
                Map.of(),
                List.of(),
                "NONE",
                0,
                warmUserCount,
                objectMapper
        );
    }

    /**
     * Xây dựng chỉ mục đồng nhất kết hợp Catalog thật + Cụm sản phẩm SPMF + Luật kết hợp SPMF active.
     */
    public static HybridRecommendationModel buildUnified(
            List<ProductFeatureRecord> products,
            Map<Long, Set<Long>> fallbackRealOrderBaskets,
            Map<Long, String> productClusterLabels,
            List<MinedAssociationSignal> activeMinedRules,
            String miningRuleOrigin,
            int minedTransactionCount,
            int warmUserCount,
            ObjectMapper objectMapper
    ) {
        long startNs = System.nanoTime();
        Map<Long, ProductFeatureRecord> productsById = new LinkedHashMap<>();
        Map<Long, ParsedSpec> parsedSpecsById = new HashMap<>();
        Map<Long, String> categoryTypeById = new HashMap<>();
        Map<Long, String> safeClusters = productClusterLabels != null ? Map.copyOf(productClusterLabels) : Map.of();

        // 1. Parse specification (Key:Value tiếng Việt hoặc JSON) & trích xuất đặc trưng TF-IDF + nhãn cụm SPMF
        Map<Long, Map<String, Double>> rawTermCounts = new HashMap<>();
        Map<String, Integer> documentFrequency = new HashMap<>();

        double ratingSum = 0.0;
        int ratingProductCount = 0;
        int maxSold = 1;
        int maxStock = 1;

        for (ProductFeatureRecord p : products) {
            productsById.put(p.id(), p);
            ParsedSpec spec = HardwareSpecParser.parse(p.specificationJson(), p.name(), objectMapper);
            parsedSpecsById.put(p.id(), spec);
            String catType = resolveCategoryType(p, spec);
            categoryTypeById.put(p.id(), catType);

            String clusterLabel = safeClusters.get(p.id());
            Map<String, Double> tfMap = extractWeightedTerms(p, spec, catType, clusterLabel);
            rawTermCounts.put(p.id(), tfMap);
            for (String term : tfMap.keySet()) {
                documentFrequency.merge(term, 1, Integer::sum);
            }

            double effectiveRating = resolveEffectiveRating(p, spec);
            if (effectiveRating > 0) {
                ratingSum += effectiveRating;
                ratingProductCount++;
            }
            if (p.soldCount() > maxSold) {
                maxSold = p.soldCount();
            }
            if (p.availableStock() > maxStock) {
                maxStock = p.availableStock();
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

        // 3. Nguồn tín hiệu mua kèm thống nhất: ưu tiên luật SPMF active (không tính trùng lặp!)
        Map<Long, Map<Long, PairSignal>> pairSignals = new HashMap<>();
        int uniquePairCount = 0;
        int activeRuleCount = activeMinedRules != null ? activeMinedRules.size() : 0;
        double adaptiveAlpha;
        String effectiveOrigin = miningRuleOrigin != null ? miningRuleOrigin : "NONE";

        if (activeRuleCount > 0) {
            adaptiveAlpha = Math.round(Math.min(0.45, Math.max(0.20, minedTransactionCount / 200.0)) * 10000.0) / 10000.0;
            for (MinedAssociationSignal rule : activeMinedRules) {
                double liftNorm = Math.min(1.0, Math.max(0.0, (rule.lift() - 1.0) / 3.0));
                double strength = Math.min(1.0, 0.60 * rule.confidence() + 0.40 * liftNorm);
                for (Long ant : rule.antecedentIds()) {
                    if (!productsById.containsKey(ant)) continue;
                    for (Long con : rule.consequentIds()) {
                        if (!productsById.containsKey(con) || ant.equals(con)) continue;
                        Map<Long, PairSignal> inner = pairSignals.computeIfAbsent(ant, k -> new HashMap<>());
                        PairSignal existing = inner.get(con);
                        if (existing == null) {
                            uniquePairCount++;
                            inner.put(con, new PairSignal(strength, rule.occurrenceCount(), rule.lift(), true));
                        } else if (strength > existing.strength()) {
                            inner.put(con, new PairSignal(strength, rule.occurrenceCount(), rule.lift(), true));
                        }
                    }
                }
            }
        } else if (fallbackRealOrderBaskets != null && !fallbackRealOrderBaskets.isEmpty()) {
            Map<Long, Map<Long, Integer>> coCounts = new HashMap<>();
            Map<Long, Integer> orderFreq = new HashMap<>();
            for (Set<Long> basket : fallbackRealOrderBaskets.values()) {
                if (basket == null || basket.isEmpty()) continue;
                List<Long> validIds = basket.stream().filter(productsById::containsKey).distinct().toList();
                for (Long pid : validIds) {
                    orderFreq.merge(pid, 1, Integer::sum);
                }
                for (int i = 0; i < validIds.size(); i++) {
                    Long a = validIds.get(i);
                    for (int j = i + 1; j < validIds.size(); j++) {
                        Long b = validIds.get(j);
                        Integer prev = coCounts.computeIfAbsent(a, k -> new HashMap<>()).merge(b, 1, Integer::sum);
                        coCounts.computeIfAbsent(b, k -> new HashMap<>()).merge(a, 1, Integer::sum);
                        if (prev != null && prev == 1) {
                            uniquePairCount++;
                        }
                    }
                }
            }
            for (Map.Entry<Long, Map<Long, Integer>> e1 : coCounts.entrySet()) {
                Long a = e1.getKey();
                int freqA = orderFreq.getOrDefault(a, 1);
                for (Map.Entry<Long, Integer> e2 : e1.getValue().entrySet()) {
                    Long b = e2.getKey();
                    int co = e2.getValue();
                    int freqB = orderFreq.getOrDefault(b, 1);
                    double sim = co / Math.sqrt((double) freqA * freqB);
                    pairSignals.computeIfAbsent(a, k -> new HashMap<>())
                            .put(b, new PairSignal(sim, co, 0.0, false));
                }
            }
            adaptiveAlpha = Math.round(Math.min(0.40, fallbackRealOrderBaskets.size() / 150.0) * 10000.0) / 10000.0;
        } else {
            adaptiveAlpha = 0.0;
        }

        // 4. Tính điểm phổ biến Bayesian Rating + SpecScore + StockDepth (Catalog-First khi chưa có đơn thật)
        double globalAvgRating = ratingProductCount > 0 ? (ratingSum / ratingProductCount) : DEFAULT_GLOBAL_RATING;
        boolean hasAnySales = products.stream().anyMatch(p -> p.soldCount() > 0);
        double logMaxSold = Math.log(1.0 + maxSold);
        double logMaxStock = Math.log(1.0 + maxStock);

        Map<Long, Double> popularityScores = new HashMap<>(products.size());
        for (ProductFeatureRecord p : products) {
            ParsedSpec spec = parsedSpecsById.get(p.id());
            double effectiveRating = resolveEffectiveRating(p, spec);
            int effectiveReviews = resolveEffectiveReviewCount(p, spec);

            double bayesRating = (BAYESIAN_PRIOR_M * globalAvgRating + effectiveRating * effectiveReviews)
                    / (BAYESIAN_PRIOR_M + effectiveReviews);
            double ratingNorm = Math.min(1.0, bayesRating / 5.0);

            double pop;
            if (hasAnySales) {
                double soldNorm = logMaxSold > 0 ? (Math.log(1.0 + p.soldCount()) / logMaxSold) : 0.0;
                pop = 0.50 * ratingNorm + 0.50 * soldNorm;
            } else {
                double specNorm = HardwareSpecParser.computeSpecScore(spec) / 100.0;
                double stockDepthNorm = logMaxStock > 0 ? (Math.log(1.0 + Math.max(0, p.availableStock())) / logMaxStock) : 0.0;
                pop = 0.85 * ratingNorm + 0.10 * specNorm + 0.05 * stockDepthNorm;
            }
            popularityScores.put(p.id(), pop);
        }

        long buildTimeMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
        return new HybridRecommendationModel(
                Collections.unmodifiableMap(productsById),
                Collections.unmodifiableMap(parsedSpecsById),
                Collections.unmodifiableMap(categoryTypeById),
                safeClusters,
                Collections.unmodifiableMap(tfidfVectors),
                pairSignals,
                Collections.unmodifiableMap(popularityScores),
                idfMap.size(),
                uniquePairCount,
                activeRuleCount,
                effectiveOrigin,
                adaptiveAlpha,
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
            if (p.availableStock() > 0) count++;
        }
        return count;
    }

    public int getVocabularySize() {
        return vocabularySize;
    }

    public int getCoPurchasePairCount() {
        return coPurchasePairCount;
    }

    public int getActiveProductClusterCount() {
        return productClusterLabels.size();
    }

    public int getActiveMiningRuleCount() {
        return activeMiningRuleCount;
    }

    public String getMiningRuleOrigin() {
        return miningRuleOrigin;
    }

    public double getAdaptiveMiningAlpha() {
        return adaptiveMiningAlpha;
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
     * 1. Gợi ý sản phẩm tương tự (Content-Based TF-IDF + SPMF Product Cluster + Log-Price Proximity).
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

        // Fallback an toàn cho danh mục gốc độc lập chưa có serial tồn kho trong nhóm
        if (samePrimary.isEmpty() && sameParent.isEmpty()) {
            List<ScoredCandidate> globalFallback = new ArrayList<>();
            for (ProductFeatureRecord cand : productsById.values()) {
                if (cand.id().equals(sourceProductId) || cand.availableStock() <= 0) {
                    continue;
                }
                double contentSim = cosineSimilarity(sourceVec, tfidfVectors.getOrDefault(cand.id(), Map.of()));
                if (contentSim <= 0.05) {
                    continue;
                }
                double priceSim = priceProximity(source.price(), cand.price());
                double pop = popularityScores.getOrDefault(cand.id(), 0.0);
                double score = 0.72 * contentSim + 0.23 * priceSim + 0.05 * pop;
                globalFallback.add(new ScoredCandidate(
                        cand,
                        score,
                        "CONTENT_SIMILARITY",
                        "Tương đồng đặc trưng cấu hình trong danh mục sản phẩm sẵn hàng"
                ));
            }
            globalFallback.sort(Comparator.comparingDouble(ScoredCandidate::score).reversed());
            return globalFallback.stream().limit(limit).map(this::toResponse).toList();
        }

        samePrimary.sort(Comparator.comparingDouble(ScoredCandidate::score).reversed());
        sameParent.sort(Comparator.comparingDouble(ScoredCandidate::score).reversed());

        List<ScoredCandidate> merged = new ArrayList<>(limit);
        for (ScoredCandidate sc : samePrimary) {
            if (merged.size() >= limit) break;
            merged.add(sc);
        }
        for (ScoredCandidate sc : sameParent) {
            if (merged.size() >= limit) break;
            merged.add(sc);
        }

        return merged.stream().map(this::toResponse).toList();
    }

    /**
     * 2. Gợi ý sản phẩm thường mua cùng & tương thích cấu hình (6 luật cứng phần cứng + SPMF Association Rules nếu có).
     */
    public List<RecommendedProductResponse> recommendBoughtTogether(Long sourceProductId, int limit) {
        ProductFeatureRecord source = productsById.get(sourceProductId);
        if (source == null || limit <= 0) {
            return List.of();
        }

        String sourceCatType = categoryTypeById.getOrDefault(sourceProductId, "OTHER");
        ParsedSpec sourceSpec = parsedSpecsById.get(sourceProductId);
        List<String> companionTypes = COMPANION_CATEGORIES.getOrDefault(sourceCatType, List.of());
        Map<Long, PairSignal> signals = pairSignals.getOrDefault(sourceProductId, Map.of());

        List<ScoredCandidate> candidates = new ArrayList<>();
        for (ProductFeatureRecord cand : productsById.values()) {
            if (cand.id().equals(sourceProductId) || cand.availableStock() <= 0) {
                continue;
            }
            if (Objects.equals(cand.primaryCategoryId(), source.primaryCategoryId())) {
                continue;
            }

            String candCatType = categoryTypeById.getOrDefault(cand.id(), "OTHER");
            ParsedSpec candSpec = parsedSpecsById.get(cand.id());

            CompatibilityCheck compat = checkHardwareCompatibility(sourceCatType, sourceSpec, candCatType, candSpec);
            if (!compat.compatible()) {
                continue;
            }

            PairSignal sig = signals.get(cand.id());
            boolean isCompanion = companionTypes.contains(candCatType);
            if (sig == null && !isCompanion) {
                continue;
            }

            double miningStrength = sig != null ? sig.strength() : 0.0;
            double companionScore = isCompanion ? 1.0 : 0.0;
            double compatBonus = compat.verifiedHardwareMatch() ? 1.0 : 0.0;
            double pop = popularityScores.getOrDefault(cand.id(), 0.0);

            double score;
            if (sig != null) {
                score = 0.50 * miningStrength + 0.25 * companionScore + 0.15 * compatBonus + 0.10 * pop;
            } else {
                score = 0.45 * companionScore + 0.35 * compatBonus + 0.20 * pop;
            }

            String strategy = sig != null
                    ? (sig.fromSpmfRule() ? "SPMF_RULE_COMPATIBLE" : "CO_PURCHASE_COMPATIBLE")
                    : "HARDWARE_COMPANION";
            String reason = buildCrossSellReason(sig, compat.detail(), source.primaryCategoryName(), cand.primaryCategoryName());
            candidates.add(new ScoredCandidate(cand, score, strategy, reason));
        }

        candidates.sort(Comparator.comparingDouble(ScoredCandidate::score).reversed());

        int maxPerCat = limit <= 4 ? 1 : 2;
        return applyCategoryDiversity(candidates, limit, maxPerCat).stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * 3. Gợi ý theo giỏ hàng hiện tại (Session/Cart Context — 100% không cần lịch sử cũ!).
     * Lọc cứng tương thích phần cứng với TẤT CẢ sản phẩm đang có trong giỏ hàng và gợi ý các món còn thiếu.
     */
    public List<RecommendedProductResponse> recommendForCart(List<Long> cartProductIds, int limit) {
        if (limit <= 0) {
            return List.of();
        }
        if (cartProductIds == null || cartProductIds.isEmpty()) {
            return recommendTrending(limit, null, "COLD_START_TRENDING");
        }

        List<ProductFeatureRecord> cartItems = cartProductIds.stream()
                .distinct()
                .map(productsById::get)
                .filter(Objects::nonNull)
                .toList();

        if (cartItems.isEmpty()) {
            return recommendTrending(limit, null, "COLD_START_TRENDING");
        }

        Set<Long> inCartIds = new HashSet<>();
        Set<Long> inCartPrimaryCats = new HashSet<>();
        Set<String> desiredCompanionTypes = new HashSet<>();
        for (ProductFeatureRecord item : cartItems) {
            inCartIds.add(item.id());
            if (item.primaryCategoryId() != null) {
                inCartPrimaryCats.add(item.primaryCategoryId());
            }
            String cType = categoryTypeById.getOrDefault(item.id(), "OTHER");
            desiredCompanionTypes.addAll(COMPANION_CATEGORIES.getOrDefault(cType, List.of()));
        }

        List<ScoredCandidate> candidates = new ArrayList<>();
        for (ProductFeatureRecord cand : productsById.values()) {
            if (cand.availableStock() <= 0 || inCartIds.contains(cand.id())) {
                continue;
            }
            if (cand.primaryCategoryId() != null && inCartPrimaryCats.contains(cand.primaryCategoryId())) {
                continue;
            }

            String candType = categoryTypeById.getOrDefault(cand.id(), "OTHER");
            ParsedSpec candSpec = parsedSpecsById.get(cand.id());

            boolean compatibleWithAll = true;
            String verifiedDetail = null;
            PairSignal bestSignal = null;

            for (ProductFeatureRecord cartItem : cartItems) {
                String srcType = categoryTypeById.getOrDefault(cartItem.id(), "OTHER");
                ParsedSpec srcSpec = parsedSpecsById.get(cartItem.id());
                CompatibilityCheck chk = checkHardwareCompatibility(srcType, srcSpec, candType, candSpec);
                if (!chk.compatible()) {
                    compatibleWithAll = false;
                    break;
                }
                if (chk.verifiedHardwareMatch() && verifiedDetail == null) {
                    verifiedDetail = chk.detail();
                }
                PairSignal sig = pairSignals.getOrDefault(cartItem.id(), Map.of()).get(cand.id());
                if (sig != null && (bestSignal == null || sig.strength() > bestSignal.strength())) {
                    bestSignal = sig;
                }
            }

            if (!compatibleWithAll) {
                continue;
            }

            boolean isCompanion = desiredCompanionTypes.contains(candType);
            if (!isCompanion && bestSignal == null) {
                continue;
            }

            double miningScore = bestSignal != null ? bestSignal.strength() : 0.0;
            double companionScore = isCompanion ? 1.0 : 0.0;
            double compatBonus = verifiedDetail != null ? 1.0 : 0.0;
            double pop = popularityScores.getOrDefault(cand.id(), 0.0);

            double score = bestSignal != null
                    ? (0.45 * miningScore + 0.25 * companionScore + 0.20 * compatBonus + 0.10 * pop)
                    : (0.42 * companionScore + 0.38 * compatBonus + 0.20 * pop);

            String reason = verifiedDetail != null
                    ? "Hoàn thiện giỏ hàng • " + verifiedDetail
                    : (bestSignal != null
                    ? String.format("Thường mua cùng sản phẩm trong giỏ (%d đơn)", bestSignal.occurrenceCount())
                    : "Phụ kiện / linh kiện bổ trợ phù hợp cho giỏ hàng hiện tại");

            candidates.add(new ScoredCandidate(cand, score, "CART_COMPANION_COMPATIBLE", reason));
        }

        candidates.sort(Comparator.comparingDouble(ScoredCandidate::score).reversed());
        return applyCategoryDiversity(candidates, limit, 1).stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * 4. Gợi ý cá nhân hóa cho người dùng (User Profile Vector + Adaptive Mining Affinity + Popularity).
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

        double miningWeight = pairSignals.isEmpty() ? 0.0 : Math.max(0.25, adaptiveMiningAlpha);
        double contentWeight = 0.85 - miningWeight;
        double popWeight = 0.15;

        List<ScoredCandidate> candidates = new ArrayList<>();
        for (ProductFeatureRecord cand : productsById.values()) {
            if (cand.availableStock() <= 0 || excluded.contains(cand.id())) {
                continue;
            }

            double profileSim = cosineSimilarity(userProfileVec, tfidfVectors.getOrDefault(cand.id(), Map.of()));
            double miningAffinity = computeMaxPairAffinity(interactedIds, cand.id());
            double pop = popularityScores.getOrDefault(cand.id(), 0.0);

            double score = contentWeight * profileSim + miningWeight * miningAffinity + popWeight * pop;
            String reason;
            if (miningAffinity >= 0.25 && profileSim >= 0.20) {
                reason = "Phù hợp gu mua sắm & thường mua cùng sản phẩm bạn quan tâm";
            } else if (miningAffinity >= 0.25) {
                reason = "Thường được mua kèm với các sản phẩm bạn quan tâm";
            } else {
                reason = "Tương đồng cấu hình với sản phẩm bạn đã yêu thích / thêm giỏ";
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
     * 5. Gợi ý sản phẩm nổi bật / xu hướng (Bayesian Rating + Spec Score + Stock Depth + Sold Count).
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
            ParsedSpec spec = parsedSpecsById.get(p.id());
            double effRating = resolveEffectiveRating(p, spec);
            String cluster = productClusterLabels.get(p.id());

            String reason;
            if (p.soldCount() > 0 && p.reviewCount() > 0) {
                reason = String.format(Locale.US, "Bán chạy (%d đã bán • %.1f★ từ %d đánh giá)",
                        p.soldCount(), p.averageRating(), p.reviewCount());
            } else if (p.soldCount() > 0) {
                reason = String.format("Sản phẩm bán chạy (%d đã bán)", p.soldCount());
            } else if (effRating > 0) {
                reason = cluster != null
                        ? String.format(Locale.US, "Đánh giá cao (%.1f★) • %s", effRating, cluster)
                        : String.format(Locale.US, "Sản phẩm nổi bật được đánh giá cao (%.1f★)", effRating);
            } else {
                reason = cluster != null
                        ? "Sản phẩm nổi bật sẵn hàng • " + cluster
                        : "Sản phẩm nổi bật sẵn hàng tại PC Store";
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
    // CÁC HÀM TOÁN HỌC, TRÍCH XUẤT ĐẶC TRƯNG & 6 LUẬT TƯƠNG THÍCH PHẦN CỨNG
    // =========================================================================

    private double computeMaxPairAffinity(List<Long> interactedIds, Long candidateId) {
        double best = 0.0;
        for (Long srcId : interactedIds) {
            if (srcId.equals(candidateId)) continue;
            PairSignal sig = pairSignals.getOrDefault(srcId, Map.of()).get(candidateId);
            if (sig != null && sig.strength() > best) {
                best = sig.strength();
            }
        }
        return best;
    }

    private static double resolveEffectiveRating(ProductFeatureRecord p, ParsedSpec spec) {
        if (p.reviewCount() > 0 && p.averageRating() > 0) {
            return p.averageRating();
        }
        if (spec != null && spec.ratingAvg() != null && spec.ratingAvg() > 0) {
            return Math.min(5.0, spec.ratingAvg());
        }
        return 0.0;
    }

    private static int resolveEffectiveReviewCount(ProductFeatureRecord p, ParsedSpec spec) {
        if (p.reviewCount() > 0) {
            return p.reviewCount();
        }
        if (spec != null && spec.ratingCount() != null && spec.ratingCount() > 0) {
            return Math.min(20, spec.ratingCount());
        }
        if (spec != null && spec.ratingAvg() != null && spec.ratingAvg() > 0) {
            return 5;
        }
        return 0;
    }

    /**
     * Bộ lọc cứng 6 luật tương thích phần cứng PC (Knowledge-Based / Constraint-Based Filtering).
     */
    private static CompatibilityCheck checkHardwareCompatibility(
            String srcType, ParsedSpec srcSpec,
            String candType, ParsedSpec candSpec
    ) {
        if (srcSpec == null || candSpec == null) {
            return CompatibilityCheck.neutral();
        }

        // Luật 1: CPU <-> MAINBOARD (Socket bắt buộc trùng khớp)
        if (("CPU".equals(srcType) && "MAINBOARD".equals(candType))
                || ("MAINBOARD".equals(srcType) && "CPU".equals(candType))) {
            String s1 = srcSpec.socket();
            String s2 = candSpec.socket();
            if (s1 != null && s2 != null) {
                if (!s1.equalsIgnoreCase(s2)) return CompatibilityCheck.incompatible();
                return CompatibilityCheck.verified("Tương thích Socket " + s1.toUpperCase(Locale.ROOT));
            }
        }

        // Luật 2: MAINBOARD <-> RAM (Chuẩn DDR & Form Factor U-DIMM; chặn SO-DIMM Laptop)
        if (("MAINBOARD".equals(srcType) && "RAM".equals(candType))
                || ("RAM".equals(srcType) && "MAINBOARD".equals(candType))) {
            ParsedSpec mbSpec = "MAINBOARD".equals(srcType) ? srcSpec : candSpec;
            ParsedSpec ramSpec = "RAM".equals(srcType) ? srcSpec : candSpec;
            if ("SODIMM".equalsIgnoreCase(ramSpec.ramFormFactor())) {
                return CompatibilityCheck.incompatible();
            }
            if (mbSpec.ramType() != null && ramSpec.ramType() != null) {
                if (!containsRamGeneration(mbSpec.ramType(), ramSpec.ramType())) {
                    return CompatibilityCheck.incompatible();
                }
                return CompatibilityCheck.verified("Chuẩn bộ nhớ " + ramSpec.ramType().toUpperCase(Locale.ROOT));
            }
        }

        // Luật 3: CPU <-> RAM (Chuẩn DDR hỗ trợ & chặn SO-DIMM Laptop)
        if (("CPU".equals(srcType) && "RAM".equals(candType))
                || ("RAM".equals(srcType) && "CPU".equals(candType))) {
            ParsedSpec cpuSpec = "CPU".equals(srcType) ? srcSpec : candSpec;
            ParsedSpec ramSpec = "RAM".equals(srcType) ? srcSpec : candSpec;
            if ("SODIMM".equalsIgnoreCase(ramSpec.ramFormFactor())) {
                return CompatibilityCheck.incompatible();
            }
            if (cpuSpec.ramType() != null && ramSpec.ramType() != null) {
                if (!containsRamGeneration(cpuSpec.ramType(), ramSpec.ramType())) {
                    return CompatibilityCheck.incompatible();
                }
                return CompatibilityCheck.verified("Hỗ trợ RAM " + ramSpec.ramType().toUpperCase(Locale.ROOT));
            }
        }

        // Luật 3b: LAPTOP <-> RAM (Yêu cầu SO-DIMM nếu khai báo, chặn U-DIMM Desktop / R-DIMM Server)
        if (("LAPTOP".equals(srcType) && "RAM".equals(candType))
                || ("RAM".equals(srcType) && "LAPTOP".equals(candType))) {
            ParsedSpec laptopSpec = "LAPTOP".equals(srcType) ? srcSpec : candSpec;
            ParsedSpec ramSpec = "RAM".equals(srcType) ? srcSpec : candSpec;
            if (ramSpec.ramFormFactor() != null && !"SODIMM".equalsIgnoreCase(ramSpec.ramFormFactor())) {
                return CompatibilityCheck.incompatible();
            }
            if (laptopSpec.ramType() != null && ramSpec.ramType() != null) {
                if (!containsRamGeneration(laptopSpec.ramType(), ramSpec.ramType())) {
                    return CompatibilityCheck.incompatible();
                }
                return CompatibilityCheck.verified("RAM Laptop SO-DIMM " + ramSpec.ramType().toUpperCase(Locale.ROOT));
            }
        }

        // Luật 4: GPU <-> PSU (Công suất PSU >= công suất khuyến nghị của GPU)
        if (("GPU".equals(srcType) && "PSU".equals(candType))
                || ("PSU".equals(srcType) && "GPU".equals(candType))) {
            Integer recW = "GPU".equals(srcType) ? srcSpec.recommendedPsuWattage() : candSpec.recommendedPsuWattage();
            Integer psuW = "PSU".equals(srcType) ? srcSpec.psuWattage() : candSpec.psuWattage();
            if (recW != null && psuW != null) {
                if (psuW < recW) return CompatibilityCheck.incompatible();
                return CompatibilityCheck.verified("Công suất nguồn " + psuW + "W đạt chuẩn >= " + recW + "W");
            }
        }

        // Luật 5: MAINBOARD <-> CASE (Vỏ Case phải hỗ trợ kích thước ATX / E-ATX / mATX / ITX của Mainboard)
        if (("MAINBOARD".equals(srcType) && "CASE".equals(candType))
                || ("CASE".equals(srcType) && "MAINBOARD".equals(candType))) {
            ParsedSpec mbSpec = "MAINBOARD".equals(srcType) ? srcSpec : candSpec;
            ParsedSpec caseSpec = "CASE".equals(srcType) ? srcSpec : candSpec;
            String mbForm = mbSpec.boardFormFactor();
            Set<String> supportedForms = caseSpec.caseSupportedBoardFormFactors();
            if (mbForm != null && supportedForms != null && !supportedForms.isEmpty()) {
                if (!supportedForms.contains(mbForm)) {
                    return CompatibilityCheck.incompatible();
                }
                return CompatibilityCheck.verified("Vỏ case hỗ trợ chuẩn Mainboard " + mbForm);
            }
        }

        // Luật 6: CPU / MAINBOARD <-> COOLER (Tản nhiệt phải hỗ trợ Socket tương ứng)
        if ((("CPU".equals(srcType) || "MAINBOARD".equals(srcType)) && "COOLER".equals(candType))
                || ("COOLER".equals(srcType) && ("CPU".equals(candType) || "MAINBOARD".equals(candType)))) {
            ParsedSpec targetSpec = "COOLER".equals(srcType) ? candSpec : srcSpec;
            ParsedSpec coolerSpec = "COOLER".equals(srcType) ? srcSpec : candSpec;
            String targetSocket = targetSpec.socket();
            Set<String> coolerSockets = coolerSpec.coolerSupportedSockets();
            if (targetSocket != null && coolerSockets != null && !coolerSockets.isEmpty()) {
                if (!coolerSockets.contains(targetSocket)) {
                    return CompatibilityCheck.incompatible();
                }
                return CompatibilityCheck.verified("Tản nhiệt hỗ trợ Socket " + targetSocket);
            }
        }

        return CompatibilityCheck.neutral();
    }

    private static boolean containsRamGeneration(String supported, String target) {
        String s = supported.toUpperCase(Locale.ROOT);
        String t = target.toUpperCase(Locale.ROOT);
        if (s.equals(t)) return true;
        if (t.contains("DDR5") && s.contains("DDR5")) return true;
        if (t.contains("DDR4") && s.contains("DDR4")) return true;
        return t.contains("DDR3") && s.contains("DDR3");
    }

    /**
     * Ánh xạ loại linh kiện chuẩn theo ưu tiên: JSON hint (nếu có) -> 35 category_id V2 -> Tên danh mục.
     */
    private static String resolveCategoryType(ProductFeatureRecord p, ParsedSpec spec) {
        if (spec != null && spec.categoryTypeHint() != null) {
            return spec.categoryTypeHint().toUpperCase(Locale.ROOT);
        }
        if (p.primaryCategoryId() != null) {
            String byId = switch (p.primaryCategoryId().intValue()) {
                case 10001, 10002, 10003, 10004 -> "LAPTOP";
                case 10005, 10006, 10007, 10008 -> "PC_BUNDLE";
                case 10009 -> "CPU";
                case 10010 -> "MAINBOARD";
                case 10011 -> "RAM";
                case 10012 -> "GPU";
                case 10013, 10014 -> "SSD";
                case 10015 -> "PSU";
                case 10016 -> "CASE";
                case 10017, 10018, 10019, 10020 -> "COOLER";
                case 10021 -> "MONITOR";
                case 10023 -> "KEYBOARD";
                case 10024 -> "MOUSE";
                case 10025 -> "HEADPHONES";
                case 10026 -> "FURNITURE";
                case 10022, 10027, 10029, 10030, 10031, 10032 -> "ACCESSORY";
                case 10033 -> "NETWORK";
                case 10034 -> "OFFICE_DEVICE";
                case 10035 -> "SOFTWARE";
                default -> null;
            };
            if (byId != null) {
                return byId;
            }
        }
        return resolveCategoryTypeFromName(p.primaryCategoryName());
    }

    private static String resolveCategoryTypeFromName(String categoryName) {
        if (categoryName == null || categoryName.isBlank()) return "OTHER";
        String n = HardwareSpecParser.stripDiacritics(categoryName).toLowerCase(Locale.ROOT);
        if (n.contains("laptop")) return "LAPTOP";
        if (n.contains("cpu") || n.contains("vi xu ly")) return "CPU";
        if (n.contains("mainboard") || n.contains("bo mach chu")) return "MAINBOARD";
        if (n.contains("ram")) return "RAM";
        if (n.contains("vga") || n.contains("card man hinh") || n.contains("card do hoa")) return "GPU";
        if (n.contains("ssd") || n.contains("hdd") || n.contains("o cung")) return "SSD";
        if (n.contains("psu") || n.contains("nguon")) return "PSU";
        if (n.contains("case") || n.contains("vo may")) return "CASE";
        if (n.contains("tan nhiet") || n.contains("quat")) return "COOLER";
        if (n.contains("man hinh")) return "MONITOR";
        if (n.contains("ban phim")) return "KEYBOARD";
        if (n.contains("chuot")) return "MOUSE";
        if (n.contains("tai nghe") || n.contains("loa")) return "HEADPHONES";
        if (n.contains("ghe") || n.contains("ban ")) return "FURNITURE";
        if (n.contains("mang")) return "NETWORK";
        if (n.contains("van phong")) return "OFFICE_DEVICE";
        if (n.contains("phan mem")) return "SOFTWARE";
        if (n.contains("pc")) return "PC_BUNDLE";
        if (n.contains("phu kien") || n.contains("pad") || n.contains("tay cam") || n.contains("webcam")) return "ACCESSORY";
        return "OTHER";
    }

    private static Map<String, Double> extractWeightedTerms(
            ProductFeatureRecord p,
            ParsedSpec spec,
            String catType,
            String clusterLabel
    ) {
        Map<String, Double> counts = new HashMap<>();

        addTerm(counts, "cat:" + catType.toLowerCase(Locale.ROOT), 3.0);
        if (p.brandName() != null && !p.brandName().isBlank()) {
            addTerm(counts, "brand:" + normalizeToken(p.brandName()), 2.2);
        }
        if (p.primaryCategoryName() != null && !p.primaryCategoryName().isBlank()) {
            addTerm(counts, "catname:" + normalizeToken(p.primaryCategoryName()), 2.0);
        }
        if (clusterLabel != null && !clusterLabel.isBlank()) {
            addTerm(counts, "cluster:" + normalizeToken(clusterLabel), 2.0);
        }

        if (spec != null) {
            addValueToken(counts, "segment", spec.segment(), 3.0);
            addValueToken(counts, "socket", spec.socket(), 3.5);
            addValueToken(counts, "ram_type", spec.ramType(), 3.0);
            addValueToken(counts, "ram_form", spec.ramFormFactor(), 2.2);
            addValueToken(counts, "board_form", spec.boardFormFactor(), 2.4);
            addValueToken(counts, "cpu_brand", spec.cpuBrand(), 2.0);
            addValueToken(counts, "cpu_tier", spec.cpuTier(), 2.5);
            addValueToken(counts, "gpu_brand", spec.gpuBrand(), 1.8);
            if (spec.dedicatedGpu()) {
                addTerm(counts, "gpu_type:dedicated", 2.5);
            }
            addValueToken(counts, "chipset", spec.chipset(), 3.2);
            addValueToken(counts, "gpu_model", spec.gpuModel(), 2.4);
            addValueToken(counts, "panel_type", spec.panelType(), 2.5);
            addValueToken(counts, "interface", spec.interfaceType(), 1.8);
            addValueToken(counts, "cooler_type", spec.coolerType(), 2.2);
            addValueToken(counts, "switches", spec.switches(), 2.2);
            addValueToken(counts, "connection_type", spec.connectionType(), 2.0);
            addValueToken(counts, "efficiency", spec.efficiency(), 1.8);
            addValueToken(counts, "os", spec.os(), 1.8);

            if (spec.ramGb() != null) addTerm(counts, "spec_ram:" + spec.ramGb() + "gb", 2.0);
            if (spec.storageGb() != null) addTerm(counts, "spec_cap:" + spec.storageGb() + "gb", 2.0);
            if (spec.vramGb() != null) addTerm(counts, "spec_vram:" + spec.vramGb() + "gb", 2.5);
            if (spec.psuWattage() != null) addTerm(counts, "spec_psu:" + ((spec.psuWattage() / 100) * 100) + "w", 2.2);
            if (spec.refreshRateHz() != null) {
                int hz = spec.refreshRateHz();
                String hzBucket = hz >= 240 ? "240hz_plus" : (hz >= 144 ? "144hz_gaming" : "standard_hz");
                addTerm(counts, "spec_hz:" + hzBucket, 2.5);
            }

            // Trích xuất thêm từ các cặp Key: Value thực của NguyenCongPC để làm giàu từ vựng TF-IDF
            for (Map.Entry<String, String> entry : spec.rawAttributes().entrySet()) {
                String normKey = HardwareSpecParser.stripDiacritics(entry.getKey()).toLowerCase(Locale.ROOT).trim();
                String val = entry.getValue();
                if (SKIPPED_RAW_ATTR_KEYS.contains(normKey) || val == null || val.length() > 64) {
                    continue;
                }
                for (String tok : tokenizeText(val)) {
                    addTerm(counts, "spec_tok:" + tok, 0.7);
                }
            }
        }

        if (p.name() != null) {
            for (String token : tokenizeText(p.name())) {
                addTerm(counts, "txt:" + token, 1.0);
            }
        }
        return counts;
    }

    private static void addValueToken(Map<String, Double> counts, String prefix, String val, double weight) {
        if (val == null || val.isBlank()) return;
        String norm = normalizeToken(val);
        if (!norm.isEmpty()) {
            addTerm(counts, prefix + ":" + norm, weight);
        }
        for (String sub : tokenizeText(val)) {
            addTerm(counts, prefix + "_tok:" + sub, weight * 0.5);
        }
    }

    private static void addTerm(Map<String, Double> counts, String term, double weight) {
        if (term != null && !term.isBlank() && weight > 0) {
            counts.merge(term, weight, Double::sum);
        }
    }

    private static List<String> tokenizeText(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        String ascii = HardwareSpecParser.stripDiacritics(raw).toLowerCase(Locale.ROOT);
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
        String ascii = HardwareSpecParser.stripDiacritics(raw).toLowerCase(Locale.ROOT);
        return NON_ALNUM.matcher(ascii).replaceAll("_").replaceAll("^_+|_+$", "");
    }

    private static Map<String, Double> normalizeL2(Map<String, Double> vector) {
        double sumSq = 0.0;
        for (double v : vector.values()) sumSq += v * v;
        if (sumSq <= 0.0) return Map.of();
        double norm = Math.sqrt(sumSq);
        Map<String, Double> normalized = new HashMap<>(vector.size());
        for (Map.Entry<String, Double> e : vector.entrySet()) {
            normalized.put(e.getKey(), e.getValue() / norm);
        }
        return normalized;
    }

    private static double cosineSimilarity(Map<String, Double> a, Map<String, Double> b) {
        if (a.isEmpty() || b.isEmpty()) return 0.0;
        Map<String, Double> smaller = a.size() <= b.size() ? a : b;
        Map<String, Double> larger = a.size() <= b.size() ? b : a;
        double dot = 0.0;
        for (Map.Entry<String, Double> e : smaller.entrySet()) {
            Double bv = larger.get(e.getKey());
            if (bv != null) dot += e.getValue() * bv;
        }
        return Math.max(0.0, Math.min(1.0, dot));
    }

    private static double priceProximity(Long priceA, Long priceB) {
        if (priceA == null || priceB == null
                || priceA < MIN_MEANINGFUL_PRICE_VND || priceB < MIN_MEANINGFUL_PRICE_VND) {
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
            if (result.size() >= limit) break;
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
            if (result.size() >= limit) break;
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
        String cluster = productClusterLabels.get(cand.id());
        if (Objects.equals(source.brandId(), cand.brandId()) && priceSim >= 0.75) {
            return "Cùng thương hiệu " + cand.brandName() + ", tương đồng cấu hình & phân khúc giá";
        }
        if ("CPU".equals(catType) || "MAINBOARD".equals(catType)) {
            ParsedSpec sSpec = parsedSpecsById.get(source.id());
            ParsedSpec cSpec = parsedSpecsById.get(cand.id());
            String s1 = sSpec != null ? sSpec.socket() : null;
            String s2 = cSpec != null ? cSpec.socket() : null;
            if (s1 != null && s1.equalsIgnoreCase(s2)) {
                return "Cùng chuẩn Socket " + s1.toUpperCase(Locale.ROOT) + " & tương đồng hiệu năng";
            }
        }
        if (cluster != null && Objects.equals(cluster, productClusterLabels.get(source.id()))) {
            return "Cùng " + cluster + " & tương đồng thông số kỹ thuật";
        }
        if (priceSim >= 0.80) {
            return "Tương đồng thông số kỹ thuật & cùng tầm giá";
        }
        return "Tương đồng thông số cấu hình trong nhóm " + (cand.primaryCategoryName() != null ? cand.primaryCategoryName() : "sản phẩm");
    }

    private static String buildCrossSellReason(
            PairSignal sig,
            String compatDetail,
            String srcCatName,
            String candCatName
    ) {
        if (sig != null && sig.fromSpmfRule()) {
            String base = String.format(Locale.US, "Luật SPMF (Lift %.2f • %d đơn)", sig.lift(), sig.occurrenceCount());
            return compatDetail != null ? base + " • " + compatDetail : base;
        }
        if (sig != null && sig.occurrenceCount() > 0 && compatDetail != null) {
            return String.format("Thường mua cùng (%d đơn) • %s", sig.occurrenceCount(), compatDetail);
        }
        if (sig != null && sig.occurrenceCount() > 0) {
            return String.format("Khách hàng thường mua kèm (%d đơn hàng)", sig.occurrenceCount());
        }
        if (compatDetail != null) {
            return "Linh kiện phối ghép tương thích • " + compatDetail;
        }
        return "Gợi ý mua kèm " + (candCatName != null ? candCatName : "phụ kiện")
                + " cho " + (srcCatName != null ? srcCatName : "sản phẩm này");
    }

    private RecommendedProductResponse toResponse(ScoredCandidate sc) {
        ProductFeatureRecord p = sc.product();
        ParsedSpec spec = parsedSpecsById.get(p.id());
        double effRating = resolveEffectiveRating(p, spec);
        double roundedScore = Math.round(sc.score() * 10000.0) / 10000.0;
        double roundedRating = Math.round(effRating * 100.0) / 100.0;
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

    private record PairSignal(double strength, int occurrenceCount, double lift, boolean fromSpmfRule) {}

    private record ScoredCandidate(ProductFeatureRecord product, double score, String strategy, String reason) {}

    private record CompatibilityCheck(boolean compatible, boolean verifiedHardwareMatch, String detail) {
        static CompatibilityCheck incompatible() { return new CompatibilityCheck(false, false, null); }
        static CompatibilityCheck neutral() { return new CompatibilityCheck(true, false, null); }
        static CompatibilityCheck verified(String detail) { return new CompatibilityCheck(true, true, detail); }
    }
}
