package com.datn.pc_store.modules.recommendation.repository;

import com.datn.pc_store.modules.product.enums.ProductType;
import com.datn.pc_store.modules.recommendation.engine.HybridRecommendationModel;
import com.datn.pc_store.modules.recommendation.engine.ProductFeatureRecord;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Truy vấn đọc dữ liệu thật từ catalog, tồn kho, giỏ hàng/yêu thích và kết quả khai phá SPMF active
 * (`mining_product_clusters`, `mining_association_rules`) để cung cấp cho RecommendationService.
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class RecommendationDataRepository {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public List<ProductFeatureRecord> loadActiveProducts(boolean excludeSeedOrders, long demoSeedMaxOrderId) {
        return loadActiveProducts(excludeSeedOrders, demoSeedMaxOrderId, 30200L);
    }

    public List<ProductFeatureRecord> loadActiveProducts(
            boolean excludeSeedOrders,
            long demoSeedMaxOrderId,
            long demoSeedMaxReviewId
    ) {
        Map<Long, Set<Long>> allCategoriesByProduct = new HashMap<>();
        jdbcTemplate.query(
                "SELECT product_id, category_id FROM category_products",
                rs -> {
                    allCategoriesByProduct.computeIfAbsent(rs.getLong("product_id"), k -> new HashSet<>())
                            .add(rs.getLong("category_id"));
                }
        );

        Map<Long, Integer> inStockMap = new HashMap<>();
        jdbcTemplate.query(
                """
                SELECT product_id, COUNT(id) AS cnt
                FROM product_serials
                WHERE status = 2 AND is_terminated = 0
                GROUP BY product_id
                """,
                rs -> {
                    inStockMap.put(rs.getLong("product_id"), rs.getInt("cnt"));
                }
        );

        Map<Long, Integer> reservedMap = new HashMap<>();
        jdbcTemplate.query(
                """
                SELECT oi.product_id,
                       COALESCE(SUM(GREATEST(0, oi.quantity - COALESCE(assigned.cnt, 0))), 0) AS unassigned_qty
                FROM order_items oi
                JOIN orders o ON o.id = oi.order_id
                LEFT JOIN (
                    SELECT order_item_id, COUNT(id) AS cnt
                    FROM order_item_serial
                    GROUP BY order_item_id
                ) assigned ON assigned.order_item_id = oi.id
                WHERE o.status IN (0, 1)
                GROUP BY oi.product_id
                """,
                rs -> {
                    reservedMap.put(rs.getLong("product_id"), rs.getInt("unassigned_qty"));
                }
        );

        Map<Long, double[]> ratingStatsMap = new HashMap<>();
        if (excludeSeedOrders) {
            jdbcTemplate.query(
                    """
                    SELECT product_id, AVG(rating) AS avg_rating, COUNT(id) AS review_cnt
                    FROM product_reviews
                    WHERE id > ?
                    GROUP BY product_id
                    """,
                    rs -> {
                        ratingStatsMap.put(
                                rs.getLong("product_id"),
                                new double[]{rs.getDouble("avg_rating"), rs.getInt("review_cnt")}
                        );
                    },
                    demoSeedMaxReviewId
            );
        } else {
            jdbcTemplate.query(
                    """
                    SELECT product_id, AVG(rating) AS avg_rating, COUNT(id) AS review_cnt
                    FROM product_reviews
                    GROUP BY product_id
                    """,
                    rs -> {
                        ratingStatsMap.put(
                                rs.getLong("product_id"),
                                new double[]{rs.getDouble("avg_rating"), rs.getInt("review_cnt")}
                        );
                    }
            );
        }

        Map<Long, Integer> soldMap = new HashMap<>();
        if (excludeSeedOrders) {
            jdbcTemplate.query(
                    """
                    SELECT oi.product_id, COALESCE(SUM(oi.quantity), 0) AS sold_qty
                    FROM order_items oi
                    JOIN orders o ON o.id = oi.order_id
                    WHERE o.status = 4 AND o.id > ?
                    GROUP BY oi.product_id
                    """,
                    rs -> {
                        soldMap.put(rs.getLong("product_id"), rs.getInt("sold_qty"));
                    },
                    demoSeedMaxOrderId
            );
        } else {
            jdbcTemplate.query(
                    """
                    SELECT oi.product_id, COALESCE(SUM(oi.quantity), 0) AS sold_qty
                    FROM order_items oi
                    JOIN orders o ON o.id = oi.order_id
                    WHERE o.status = 4
                    GROUP BY oi.product_id
                    """,
                    rs -> {
                        soldMap.put(rs.getLong("product_id"), rs.getInt("sold_qty"));
                    }
            );
        }

        List<ProductFeatureRecord> records = new ArrayList<>();
        jdbcTemplate.query(
                """
                SELECT p.id, p.name, p.code, p.slug, p.price, p.image_url, p.specification,
                       p.product_type, p.brand_id, b.name AS brand_name,
                       cp.category_id AS primary_category_id,
                       c.name AS primary_category_name,
                       c.parent_id AS parent_category_id
                FROM products p
                LEFT JOIN brands b ON b.id = p.brand_id
                LEFT JOIN category_products cp ON cp.product_id = p.id AND cp.is_primary = 1
                LEFT JOIN categories c ON c.id = cp.category_id
                WHERE p.is_deleted = 0 AND p.status = 1
                ORDER BY p.id ASC
                """,
                rs -> {
                    long pid = rs.getLong("id");
                    int availableStock = Math.max(0, inStockMap.getOrDefault(pid, 0) - reservedMap.getOrDefault(pid, 0));

                    double[] rStats = ratingStatsMap.get(pid);
                    double avgRating = rStats != null ? rStats[0] : 0.0;
                    int reviewCnt = rStats != null ? (int) rStats[1] : 0;
                    int soldCnt = soldMap.getOrDefault(pid, 0);

                    long rawBrandId = rs.getLong("brand_id");
                    Long brandId = rs.wasNull() ? null : rawBrandId;

                    long rawPrimCatId = rs.getLong("primary_category_id");
                    Long primCatId = rs.wasNull() ? null : rawPrimCatId;

                    long rawParentCatId = rs.getLong("parent_category_id");
                    Long parentCatId = rs.wasNull() ? null : rawParentCatId;

                    long rawPrice = rs.getLong("price");
                    Long price = rs.wasNull() ? null : rawPrice;

                    ProductType productType = rs.getInt("product_type") == 1 ? ProductType.PC : ProductType.OTHER;

                    records.add(new ProductFeatureRecord(
                            pid,
                            rs.getString("name"),
                            rs.getString("code"),
                            rs.getString("slug"),
                            price,
                            rs.getString("image_url"),
                            rs.getString("specification"),
                            productType,
                            brandId,
                            rs.getString("brand_name"),
                            primCatId,
                            rs.getString("primary_category_name"),
                            parentCatId,
                            allCategoriesByProduct.getOrDefault(pid, Set.of()),
                            availableStock,
                            avgRating,
                            reviewCnt,
                            soldCnt
                    ));
                }
        );

        return records;
    }

    /**
     * Nạp nhãn phân cụm sản phẩm thật từ bảng mining_product_clusters (run is_active = 1).
     */
    public Map<Long, String> loadActiveProductClusters() {
        Map<Long, String> map = new HashMap<>();
        try {
            jdbcTemplate.query(
                    """
                    SELECT mpc.product_id, mpc.cluster_label
                    FROM mining_product_clusters mpc
                    JOIN mining_model_runs r ON r.id = mpc.run_id
                    WHERE r.model_type = 3 AND r.is_active = 1 AND r.status = 1
                    """,
                    rs -> {
                        map.put(rs.getLong("product_id"), rs.getString("cluster_label"));
                    }
            );
        } catch (Exception e) {
            log.debug("Chưa đọc được mining_product_clusters: {}", e.getMessage());
        }
        return map;
    }

    /**
     * Nạp luật kết hợp đang active từ bảng mining_association_rules (SPMF).
     * Khi allowDemoRules = false: chỉ nạp luật có data_origin = 0 (REAL) để bảo đảm không trộn đơn giả.
     */
    public ActiveMiningRulesSnapshot loadActiveAssociationRules(boolean allowDemoRules) {
        try {
            String originClause = allowDemoRules ? "" : "AND r.data_origin = 0";
            List<Map<String, Object>> activeRuns = jdbcTemplate.queryForList(
                    """
                    SELECT r.id, r.data_origin, r.metrics_json
                    FROM mining_model_runs r
                    WHERE r.model_type = 0 AND r.is_active = 1 AND r.status = 1 %s
                    ORDER BY r.finished_at DESC, r.id DESC
                    LIMIT 1
                    """.formatted(originClause)
            );
            if (activeRuns.isEmpty()) {
                return new ActiveMiningRulesSnapshot(List.of(), "NONE", 0);
            }

            Map<String, Object> runRow = activeRuns.get(0);
            long runId = ((Number) runRow.get("id")).longValue();
            int originCode = ((Number) runRow.get("data_origin")).intValue();
            String originName = originCode == 0 ? "REAL" : "DEMO_BENCHMARK";
            int txCount = extractTransactionCount((String) runRow.get("metrics_json"));

            List<HybridRecommendationModel.MinedAssociationSignal> rules = new ArrayList<>();
            jdbcTemplate.query(
                    """
                    SELECT antecedent_ids_json, consequent_ids_json, support, confidence, lift, occurrence_count
                    FROM mining_association_rules
                    WHERE run_id = ?
                    ORDER BY lift DESC, confidence DESC
                    """,
                    rs -> {
                        List<Long> ants = parseIdList(rs.getString("antecedent_ids_json"));
                        List<Long> cons = parseIdList(rs.getString("consequent_ids_json"));
                        if (!ants.isEmpty() && !cons.isEmpty()) {
                            rules.add(new HybridRecommendationModel.MinedAssociationSignal(
                                    ants,
                                    cons,
                                    rs.getDouble("support"),
                                    rs.getDouble("confidence"),
                                    rs.getDouble("lift"),
                                    rs.getInt("occurrence_count")
                            ));
                        }
                    },
                    runId
            );
            return new ActiveMiningRulesSnapshot(rules, originName, txCount);
        } catch (Exception e) {
            log.debug("Chưa đọc được mining_association_rules: {}", e.getMessage());
            return new ActiveMiningRulesSnapshot(List.of(), "NONE", 0);
        }
    }

    public Map<Long, Set<Long>> loadRealCompletedOrderBaskets(long demoSeedMaxOrderId) {
        Map<Long, Set<Long>> baskets = new LinkedHashMap<>();
        jdbcTemplate.query(
                """
                SELECT o.id AS order_id, oi.product_id
                FROM orders o
                JOIN order_items oi ON oi.order_id = o.id
                WHERE o.status = 4 AND o.id > ?
                """,
                rs -> {
                    baskets.computeIfAbsent(rs.getLong("order_id"), k -> new HashSet<>())
                            .add(rs.getLong("product_id"));
                },
                demoSeedMaxOrderId
        );
        return baskets;
    }

    public int countWarmUsers(boolean excludeSeedOrders, long demoSeedMaxOrderId) {
        return countWarmUsers(excludeSeedOrders, demoSeedMaxOrderId, 30200L);
    }

    public int countWarmUsers(boolean excludeSeedOrders, long demoSeedMaxOrderId, long demoSeedMaxReviewId) {
        String sql = excludeSeedOrders
                ? """
                  SELECT COUNT(DISTINCT uid) FROM (
                      SELECT user_id AS uid FROM orders WHERE status = 4 AND id > ?
                      UNION
                      SELECT customer_id AS uid FROM product_favorites
                      UNION
                      SELECT customer_id AS uid FROM carts WHERE quantity > 0
                      UNION
                      SELECT customer_id AS uid FROM product_reviews WHERE rating >= 4 AND id > ?
                  ) t
                  """
                : """
                  SELECT COUNT(DISTINCT uid) FROM (
                      SELECT user_id AS uid FROM orders WHERE status = 4
                      UNION
                      SELECT customer_id AS uid FROM product_favorites
                      UNION
                      SELECT customer_id AS uid FROM carts WHERE quantity > 0
                      UNION
                      SELECT customer_id AS uid FROM product_reviews WHERE rating >= 4
                  ) t
                  """;

        Integer count = excludeSeedOrders
                ? jdbcTemplate.queryForObject(sql, Integer.class, demoSeedMaxOrderId, demoSeedMaxReviewId)
                : jdbcTemplate.queryForObject(sql, Integer.class);
        return count != null ? count : 0;
    }

    public List<Long> loadActiveCartProductIds(Long userId) {
        List<Long> ids = new ArrayList<>();
        jdbcTemplate.query(
                """
                SELECT ci.product_id
                FROM carts c
                JOIN cart_items ci ON ci.cart_id = c.id
                WHERE c.customer_id = ?
                ORDER BY ci.id ASC
                """,
                rs -> {
                    ids.add(rs.getLong("product_id"));
                },
                userId
        );
        return ids;
    }

    public UserInteractionProfile loadUserInteractionProfile(Long userId, boolean excludeSeedOrders, long demoSeedMaxOrderId) {
        return loadUserInteractionProfile(userId, excludeSeedOrders, demoSeedMaxOrderId, 30200L);
    }

    public UserInteractionProfile loadUserInteractionProfile(
            Long userId,
            boolean excludeSeedOrders,
            long demoSeedMaxOrderId,
            long demoSeedMaxReviewId
    ) {
        Map<Long, Double> weights = new HashMap<>();
        Set<Long> purchasedProductIds = new HashSet<>();

        // 1. Đã mua thành công
        if (excludeSeedOrders) {
            jdbcTemplate.query(
                    """
                    SELECT DISTINCT oi.product_id
                    FROM orders o
                    JOIN order_items oi ON oi.order_id = o.id
                    WHERE o.user_id = ? AND o.status = 4 AND o.id > ?
                    """,
                    rs -> {
                        long pid = rs.getLong("product_id");
                        purchasedProductIds.add(pid);
                        weights.merge(pid, 3.0, Double::sum);
                    },
                    userId, demoSeedMaxOrderId
            );
        } else {
            jdbcTemplate.query(
                    """
                    SELECT DISTINCT oi.product_id
                    FROM orders o
                    JOIN order_items oi ON oi.order_id = o.id
                    WHERE o.user_id = ? AND o.status = 4
                    """,
                    rs -> {
                        long pid = rs.getLong("product_id");
                        purchasedProductIds.add(pid);
                        weights.merge(pid, 3.0, Double::sum);
                    },
                    userId
            );
        }

        // 2. Giỏ hàng hiện tại (luôn là tín hiệu ngữ cảnh trực tiếp)
        jdbcTemplate.query(
                """
                SELECT ci.product_id
                FROM carts c
                JOIN cart_items ci ON ci.cart_id = c.id
                WHERE c.customer_id = ?
                """,
                rs -> {
                    weights.merge(rs.getLong("product_id"), 2.0, Double::sum);
                },
                userId
        );

        // 3. Danh sách yêu thích
        jdbcTemplate.query(
                """
                SELECT product_id
                FROM product_favorites
                WHERE customer_id = ?
                """,
                rs -> {
                    weights.merge(rs.getLong("product_id"), 1.5, Double::sum);
                },
                userId
        );

        // 4. Đánh giá tích cực (>= 4 sao)
        if (excludeSeedOrders) {
            jdbcTemplate.query(
                    """
                    SELECT product_id
                    FROM product_reviews
                    WHERE customer_id = ? AND rating >= 4 AND id > ?
                    """,
                    rs -> {
                        weights.merge(rs.getLong("product_id"), 1.0, Double::sum);
                    },
                    userId, demoSeedMaxReviewId
            );
        } else {
            jdbcTemplate.query(
                    """
                    SELECT product_id
                    FROM product_reviews
                    WHERE customer_id = ? AND rating >= 4
                    """,
                    rs -> {
                        weights.merge(rs.getLong("product_id"), 1.0, Double::sum);
                    },
                    userId
            );
        }

        return new UserInteractionProfile(weights, purchasedProductIds);
    }

    private List<Long> parseIdList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private int extractTransactionCount(String metricsJson) {
        if (metricsJson == null || metricsJson.isBlank()) return 0;
        try {
            Map<String, Object> m = objectMapper.readValue(metricsJson, new TypeReference<>() {});
            Object tx = m.get("transactionCount");
            return tx instanceof Number n ? n.intValue() : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    public record ActiveMiningRulesSnapshot(
            List<HybridRecommendationModel.MinedAssociationSignal> rules,
            String dataOrigin,
            int transactionCount
    ) {}

    public record UserInteractionProfile(
            Map<Long, Double> interactionWeights,
            Set<Long> purchasedProductIds
    ) {}
}
