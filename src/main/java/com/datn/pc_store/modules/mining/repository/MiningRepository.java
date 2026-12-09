package com.datn.pc_store.modules.mining.repository;

import com.datn.pc_store.modules.mining.enums.MiningDataOrigin;
import com.datn.pc_store.modules.mining.enums.MiningModelType;
import com.datn.pc_store.modules.mining.enums.MiningRunStatus;
import com.datn.pc_store.modules.mining.enums.SequenceGranularity;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Repository
@RequiredArgsConstructor
public class MiningRepository {

    private final JdbcTemplate jdbcTemplate;

    // =========================================================================
    // 1. TRUY VẤN NGUỒN DỮ LIỆU ĐẦU VÀO CHO 4 PIPELINE SPMF
    // =========================================================================

    public List<CatalogProductRow> loadCatalogProductsForClustering() {
        return loadCatalogProductsForClustering(50_000L);
    }

    public List<CatalogProductRow> loadCatalogProductsForClustering(long minPriceVnd) {
        long effectiveMinPrice = Math.max(1L, minPriceVnd);
        List<CatalogProductRow> rows = new ArrayList<>();
        jdbcTemplate.query(
                """
                SELECT p.id, p.name, p.code, COALESCE(p.price, 0) AS price,
                       p.specification, cp.category_id, COALESCE(c.name, 'Khác') AS category_name
                FROM products p
                LEFT JOIN category_products cp ON cp.product_id = p.id AND cp.is_primary = 1
                LEFT JOIN categories c ON c.id = cp.category_id
                WHERE p.is_deleted = 0 AND p.status = 1 AND p.price IS NOT NULL AND p.price >= ?
                ORDER BY p.id ASC
                """,
                rs -> {
                    long catId = rs.getLong("category_id");
                    Long categoryId = rs.wasNull() ? null : catId;
                    rows.add(new CatalogProductRow(
                            rs.getLong("id"),
                            rs.getString("name"),
                            rs.getString("code"),
                            rs.getLong("price"),
                            rs.getString("specification"),
                            categoryId,
                            rs.getString("category_name")
                    ));
                },
                effectiveMinPrice
        );
        return rows;
    }

    public Map<Long, Set<Long>> loadCompletedOrderBaskets(boolean includeDemo, long demoSeedMaxOrderId) {
        String sql = includeDemo
                ? """
                  SELECT o.id AS order_id, oi.product_id
                  FROM orders o
                  JOIN order_items oi ON oi.order_id = o.id
                  JOIN products p ON p.id = oi.product_id AND p.is_deleted = 0
                  WHERE o.status = 4
                  ORDER BY o.id ASC, oi.product_id ASC
                  """
                : """
                  SELECT o.id AS order_id, oi.product_id
                  FROM orders o
                  JOIN order_items oi ON oi.order_id = o.id
                  JOIN products p ON p.id = oi.product_id AND p.is_deleted = 0
                  WHERE o.status = 4 AND o.id > ?
                  ORDER BY o.id ASC, oi.product_id ASC
                  """;

        Map<Long, Set<Long>> baskets = new LinkedHashMap<>();
        if (includeDemo) {
            jdbcTemplate.query(sql, rs -> {
                baskets.computeIfAbsent(rs.getLong("order_id"), k -> new LinkedHashSet<>())
                        .add(rs.getLong("product_id"));
            });
        } else {
            jdbcTemplate.query(sql, rs -> {
                baskets.computeIfAbsent(rs.getLong("order_id"), k -> new LinkedHashSet<>())
                        .add(rs.getLong("product_id"));
            }, demoSeedMaxOrderId);
        }
        return baskets;
    }

    /**
     * Nạp danh sách chuỗi đơn hàng theo từng user_id, sắp xếp theo thời gian tăng dần.
     * Mỗi đơn hàng là 1 itemset (chứa danh sách product_id hoặc primary category_id).
     */
    public Map<Long, List<Set<Long>>> loadCustomerOrderSequences(
            boolean includeDemo,
            long demoSeedMaxOrderId,
            SequenceGranularity granularity
    ) {
        String itemCol = granularity == SequenceGranularity.CATEGORY ? "cp.category_id" : "oi.product_id";
        String catJoin = granularity == SequenceGranularity.CATEGORY
                ? "JOIN category_products cp ON cp.product_id = oi.product_id AND cp.is_primary = 1"
                : "";
        String demoFilter = includeDemo ? "" : "AND o.id > ?";

        String sql = """
                SELECT o.user_id, o.id AS order_id, %s AS item_id
                FROM orders o
                JOIN order_items oi ON oi.order_id = o.id
                %s
                WHERE o.status = 4 %s
                ORDER BY o.user_id ASC, o.created_date ASC, o.id ASC
                """.formatted(itemCol, catJoin, demoFilter);

        Map<Long, LinkedHashMap<Long, Set<Long>>> userOrderItems = new LinkedHashMap<>();
        if (includeDemo) {
            jdbcTemplate.query(sql, rs -> {
                long uid = rs.getLong("user_id");
                long oid = rs.getLong("order_id");
                long itemId = rs.getLong("item_id");
                userOrderItems.computeIfAbsent(uid, k -> new LinkedHashMap<>())
                        .computeIfAbsent(oid, k -> new LinkedHashSet<>())
                        .add(itemId);
            });
        } else {
            jdbcTemplate.query(sql, rs -> {
                long uid = rs.getLong("user_id");
                long oid = rs.getLong("order_id");
                long itemId = rs.getLong("item_id");
                userOrderItems.computeIfAbsent(uid, k -> new LinkedHashMap<>())
                        .computeIfAbsent(oid, k -> new LinkedHashSet<>())
                        .add(itemId);
            }, demoSeedMaxOrderId);
        }

        Map<Long, List<Set<Long>>> result = new LinkedHashMap<>();
        for (Map.Entry<Long, LinkedHashMap<Long, Set<Long>>> entry : userOrderItems.entrySet()) {
            List<Set<Long>> seq = new ArrayList<>(entry.getValue().values());
            if (!seq.isEmpty()) {
                result.put(entry.getKey(), seq);
            }
        }
        return result;
    }

    public List<CustomerRfmRow> loadCustomerRfmRows(boolean includeDemo, long demoSeedMaxOrderId) {
        String demoFilter = includeDemo ? "" : "AND o.id > ?";
        String sql = """
                SELECT o.user_id,
                       u.username,
                       u.full_name,
                       GREATEST(0, DATEDIFF(CURRENT_TIMESTAMP, MAX(o.created_date))) AS recency_days,
                       COUNT(o.id) AS frequency,
                       COALESCE(SUM(o.final_amount), 0) AS monetary
                FROM orders o
                JOIN users u ON u.id = o.user_id
                WHERE o.status = 4 %s
                GROUP BY o.user_id, u.username, u.full_name
                ORDER BY o.user_id ASC
                """.formatted(demoFilter);

        List<CustomerRfmRow> rows = new ArrayList<>();
        if (includeDemo) {
            jdbcTemplate.query(sql, rs -> {
                rows.add(new CustomerRfmRow(
                        rs.getLong("user_id"),
                        rs.getString("username"),
                        rs.getString("full_name"),
                        rs.getInt("recency_days"),
                        rs.getInt("frequency"),
                        rs.getLong("monetary")
                ));
            });
        } else {
            jdbcTemplate.query(sql, rs -> {
                rows.add(new CustomerRfmRow(
                        rs.getLong("user_id"),
                        rs.getString("username"),
                        rs.getString("full_name"),
                        rs.getInt("recency_days"),
                        rs.getInt("frequency"),
                        rs.getLong("monetary")
                ));
            }, demoSeedMaxOrderId);
        }
        return rows;
    }

    public Map<Long, ProductBrief> loadProductBriefMap() {
        Map<Long, ProductBrief> map = new HashMap<>();
        jdbcTemplate.query(
                """
                SELECT p.id, p.name, p.code, COALESCE(c.name, 'Khác') AS category_name
                FROM products p
                LEFT JOIN category_products cp ON cp.product_id = p.id AND cp.is_primary = 1
                LEFT JOIN categories c ON c.id = cp.category_id
                """,
                rs -> {
                    map.put(rs.getLong("id"), new ProductBrief(
                            rs.getLong("id"),
                            rs.getString("name"),
                            rs.getString("code"),
                            rs.getString("category_name")
                    ));
                }
        );
        return map;
    }

    public Map<Long, String> loadCategoryNameMap() {
        Map<Long, String> map = new HashMap<>();
        jdbcTemplate.query("SELECT id, name FROM categories", rs -> {
            map.put(rs.getLong("id"), rs.getString("name"));
        });
        return map;
    }

    // =========================================================================
    // 2. QUẢN LÝ PHIÊN CHẠY (mining_model_runs) & LƯU KẾT QUẢ KHAI PHÁ
    // =========================================================================

    public Long insertRun(
            MiningModelType modelType,
            String algorithmName,
            MiningDataOrigin dataOrigin,
            String parametersJson,
            Long createdBy
    ) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    """
                    INSERT INTO mining_model_runs
                      (model_type, algorithm_name, data_origin, parameters_json, status, is_active, started_at, created_by)
                    VALUES (?, ?, ?, ?, ?, 0, ?, ?)
                    """,
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setInt(1, modelType.getCode());
            ps.setString(2, algorithmName);
            ps.setInt(3, dataOrigin.getCode());
            ps.setString(4, parametersJson);
            ps.setInt(5, MiningRunStatus.RUNNING.getCode());
            ps.setTimestamp(6, Timestamp.from(Instant.now()));
            if (createdBy != null) {
                ps.setLong(7, createdBy);
            } else {
                ps.setNull(7, java.sql.Types.BIGINT);
            }
            return ps;
        }, kh);
        Number key = kh.getKey();
        return key != null ? key.longValue() : null;
    }

    public void finishRun(
            Long runId,
            MiningRunStatus status,
            int recordCount,
            String metricsJson,
            String note
    ) {
        jdbcTemplate.update(
                """
                UPDATE mining_model_runs
                SET status = ?, record_count = ?, metrics_json = ?, note = ?, finished_at = ?
                WHERE id = ?
                """,
                status.getCode(),
                recordCount,
                metricsJson,
                note,
                Timestamp.from(Instant.now()),
                runId
        );
    }

    public void activateRun(Long runId, MiningModelType modelType) {
        jdbcTemplate.update(
                "UPDATE mining_model_runs SET is_active = 0 WHERE model_type = ?",
                modelType.getCode()
        );
        jdbcTemplate.update(
                "UPDATE mining_model_runs SET is_active = 1 WHERE id = ?",
                runId
        );
    }

    public Optional<MiningRunRecord> findRunById(Long runId) {
        List<MiningRunRecord> list = jdbcTemplate.query(
                "SELECT * FROM mining_model_runs WHERE id = ?",
                (rs, rowNum) -> mapRunRecord(rs),
                runId
        );
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    public Optional<MiningRunRecord> findActiveRun(MiningModelType modelType) {
        List<MiningRunRecord> list = jdbcTemplate.query(
                """
                SELECT * FROM mining_model_runs
                WHERE model_type = ? AND is_active = 1 AND status = 1
                ORDER BY finished_at DESC, id DESC
                LIMIT 1
                """,
                (rs, rowNum) -> mapRunRecord(rs),
                modelType.getCode()
        );
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    public List<MiningRunRecord> listRuns(MiningModelType modelType, MiningDataOrigin dataOrigin, int limit) {
        StringBuilder sql = new StringBuilder("SELECT * FROM mining_model_runs WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (modelType != null) {
            sql.append(" AND model_type = ?");
            params.add(modelType.getCode());
        }
        if (dataOrigin != null) {
            sql.append(" AND data_origin = ?");
            params.add(dataOrigin.getCode());
        }
        sql.append(" ORDER BY started_at DESC, id DESC LIMIT ?");
        params.add(limit);

        return jdbcTemplate.query(sql.toString(), (rs, rowNum) -> mapRunRecord(rs), params.toArray());
    }

    public void batchInsertProductClusters(Long runId, List<ProductClusterInsertRow> rows) {
        if (rows.isEmpty()) {
            return;
        }
        jdbcTemplate.batchUpdate(
                """
                INSERT INTO mining_product_clusters
                  (run_id, product_id, cluster_id, cluster_label, price_vnd, spec_score, silhouette_sample)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """,
                rows,
                200,
                (ps, r) -> {
                    ps.setLong(1, runId);
                    ps.setLong(2, r.productId());
                    ps.setInt(3, r.clusterId());
                    ps.setString(4, r.clusterLabel());
                    ps.setLong(5, r.priceVnd());
                    ps.setDouble(6, r.specScore());
                    ps.setDouble(7, r.silhouetteSample());
                }
        );
    }

    public void batchInsertAssociationRules(Long runId, List<AssociationRuleInsertRow> rows) {
        if (rows.isEmpty()) {
            return;
        }
        jdbcTemplate.batchUpdate(
                """
                INSERT INTO mining_association_rules
                  (run_id, antecedent_ids_json, consequent_ids_json, support, confidence, lift, occurrence_count)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """,
                rows,
                200,
                (ps, r) -> {
                    ps.setLong(1, runId);
                    ps.setString(2, r.antecedentIdsJson());
                    ps.setString(3, r.consequentIdsJson());
                    ps.setDouble(4, r.support());
                    ps.setDouble(5, r.confidence());
                    ps.setDouble(6, r.lift());
                    ps.setInt(7, r.occurrenceCount());
                }
        );
    }

    public void batchInsertSequentialPatterns(Long runId, List<SequentialPatternInsertRow> rows) {
        if (rows.isEmpty()) {
            return;
        }
        jdbcTemplate.batchUpdate(
                """
                INSERT INTO mining_sequential_patterns
                  (run_id, granularity, sequence_json, support_count, support_ratio)
                VALUES (?, ?, ?, ?, ?)
                """,
                rows,
                200,
                (ps, r) -> {
                    ps.setLong(1, runId);
                    ps.setInt(2, r.granularity().getCode());
                    ps.setString(3, r.sequenceJson());
                    ps.setInt(4, r.supportCount());
                    ps.setDouble(5, r.supportRatio());
                }
        );
    }

    public void batchInsertCustomerClusters(Long runId, List<CustomerClusterInsertRow> rows) {
        if (rows.isEmpty()) {
            return;
        }
        jdbcTemplate.batchUpdate(
                """
                INSERT INTO mining_customer_clusters
                  (run_id, user_id, cluster_id, cluster_label, recency_days, frequency, monetary, silhouette_sample)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                rows,
                200,
                (ps, r) -> {
                    ps.setLong(1, runId);
                    ps.setLong(2, r.userId());
                    ps.setInt(3, r.clusterId());
                    ps.setString(4, r.clusterLabel());
                    ps.setInt(5, r.recencyDays());
                    ps.setInt(6, r.frequency());
                    ps.setLong(7, r.monetary());
                    ps.setDouble(8, r.silhouetteSample());
                }
        );
    }

    // =========================================================================
    // 3. ĐỌC KẾT QUẢ KHAI PHÁ PHỤC VỤ ADMIN API
    // =========================================================================

    public List<ProductClusterRow> findProductClustersByRunId(Long runId) {
        return jdbcTemplate.query(
                """
                SELECT mpc.product_id, mpc.cluster_id, mpc.cluster_label, mpc.price_vnd,
                       mpc.spec_score, mpc.silhouette_sample
                FROM mining_product_clusters mpc
                WHERE mpc.run_id = ?
                ORDER BY mpc.cluster_id ASC, mpc.price_vnd DESC
                """,
                (rs, rowNum) -> new ProductClusterRow(
                        rs.getLong("product_id"),
                        rs.getInt("cluster_id"),
                        rs.getString("cluster_label"),
                        rs.getLong("price_vnd"),
                        rs.getDouble("spec_score"),
                        rs.getDouble("silhouette_sample")
                ),
                runId
        );
    }

    public long countProductClusterItems(Long runId, Integer clusterId, Long categoryId, String keyword) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) ");
        List<Object> params = new ArrayList<>();
        appendProductClusterItemFromAndWhere(sql, params, runId, clusterId, categoryId, keyword);
        Long count = jdbcTemplate.queryForObject(sql.toString(), Long.class, params.toArray());
        return count != null ? count : 0L;
    }

    public List<ProductClusterItemDetailRow> findProductClusterItemsPaged(
            Long runId,
            Integer clusterId,
            Long categoryId,
            String keyword,
            int limit,
            int offset
    ) {
        StringBuilder sql = new StringBuilder(
                """
                SELECT mpc.product_id,
                       COALESCE(p.name, CONCAT('SP #', mpc.product_id)) AS product_name,
                       COALESCE(p.code, '') AS product_code,
                       COALESCE(c.name, 'Khác') AS category_name,
                       mpc.cluster_id,
                       mpc.cluster_label,
                       mpc.price_vnd,
                       mpc.spec_score,
                       mpc.silhouette_sample
                """
        );
        List<Object> params = new ArrayList<>();
        appendProductClusterItemFromAndWhere(sql, params, runId, clusterId, categoryId, keyword);
        sql.append(" ORDER BY mpc.cluster_id ASC, mpc.price_vnd DESC, mpc.product_id ASC LIMIT ? OFFSET ?");
        params.add(limit);
        params.add(offset);

        return jdbcTemplate.query(
                sql.toString(),
                (rs, rowNum) -> new ProductClusterItemDetailRow(
                        rs.getLong("product_id"),
                        rs.getString("product_name"),
                        rs.getString("product_code"),
                        rs.getString("category_name"),
                        rs.getInt("cluster_id"),
                        rs.getString("cluster_label"),
                        rs.getLong("price_vnd"),
                        rs.getDouble("spec_score"),
                        rs.getDouble("silhouette_sample")
                ),
                params.toArray()
        );
    }

    private void appendProductClusterItemFromAndWhere(
            StringBuilder sql,
            List<Object> params,
            Long runId,
            Integer clusterId,
            Long categoryId,
            String keyword
    ) {
        sql.append(
                """
                FROM mining_product_clusters mpc
                LEFT JOIN products p ON p.id = mpc.product_id
                LEFT JOIN (
                    SELECT product_id, MIN(category_id) AS category_id
                    FROM category_products
                    WHERE is_primary = 1
                    GROUP BY product_id
                ) cp ON cp.product_id = mpc.product_id
                LEFT JOIN categories c ON c.id = cp.category_id
                WHERE mpc.run_id = ?
                """
        );
        params.add(runId);

        if (clusterId != null) {
            sql.append(" AND mpc.cluster_id = ?");
            params.add(clusterId);
        }
        if (categoryId != null) {
            sql.append(" AND (cp.category_id = ? OR c.parent_id = ?)");
            params.add(categoryId);
            params.add(categoryId);
        }
        if (keyword != null && !keyword.isBlank()) {
            String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
            sql.append(" AND (LOWER(COALESCE(p.name, '')) LIKE ? OR LOWER(COALESCE(p.code, '')) LIKE ?)");
            params.add(pattern);
            params.add(pattern);
        }
    }

    public List<AssociationRuleRow> findAssociationRulesByRunId(Long runId, Double minLift, Double minConfidence, int limit) {
        StringBuilder sql = new StringBuilder(
                """
                SELECT id, run_id, antecedent_ids_json, consequent_ids_json, support, confidence, lift, occurrence_count
                FROM mining_association_rules
                WHERE run_id = ?
                """
        );
        List<Object> params = new ArrayList<>();
        params.add(runId);
        if (minLift != null) {
            sql.append(" AND lift >= ?");
            params.add(minLift);
        }
        if (minConfidence != null) {
            sql.append(" AND confidence >= ?");
            params.add(minConfidence);
        }
        sql.append(" ORDER BY lift DESC, confidence DESC, occurrence_count DESC LIMIT ?");
        params.add(limit);

        return jdbcTemplate.query(
                sql.toString(),
                (rs, rowNum) -> new AssociationRuleRow(
                        rs.getLong("id"),
                        rs.getLong("run_id"),
                        rs.getString("antecedent_ids_json"),
                        rs.getString("consequent_ids_json"),
                        rs.getDouble("support"),
                        rs.getDouble("confidence"),
                        rs.getDouble("lift"),
                        rs.getInt("occurrence_count")
                ),
                params.toArray()
        );
    }

    public List<SequentialPatternRow> findSequentialPatternsByRunId(Long runId, int limit) {
        return jdbcTemplate.query(
                """
                SELECT id, run_id, granularity, sequence_json, support_count, support_ratio
                FROM mining_sequential_patterns
                WHERE run_id = ?
                ORDER BY support_count DESC, support_ratio DESC
                LIMIT ?
                """,
                (rs, rowNum) -> new SequentialPatternRow(
                        rs.getLong("id"),
                        rs.getLong("run_id"),
                        SequenceGranularity.fromCode(rs.getInt("granularity")),
                        rs.getString("sequence_json"),
                        rs.getInt("support_count"),
                        rs.getDouble("support_ratio")
                ),
                runId,
                limit
        );
    }

    public List<CustomerClusterDetailRow> findCustomerClustersByRunId(Long runId) {
        return jdbcTemplate.query(
                """
                SELECT mcc.user_id, u.username, u.full_name,
                       mcc.cluster_id, mcc.cluster_label,
                       mcc.recency_days, mcc.frequency, mcc.monetary, mcc.silhouette_sample
                FROM mining_customer_clusters mcc
                JOIN users u ON u.id = mcc.user_id
                WHERE mcc.run_id = ?
                ORDER BY mcc.cluster_id ASC, mcc.monetary DESC
                """,
                (rs, rowNum) -> new CustomerClusterDetailRow(
                        rs.getLong("user_id"),
                        rs.getString("username"),
                        rs.getString("full_name"),
                        rs.getInt("cluster_id"),
                        rs.getString("cluster_label"),
                        rs.getInt("recency_days"),
                        rs.getInt("frequency"),
                        rs.getLong("monetary"),
                        rs.getDouble("silhouette_sample")
                ),
                runId
        );
    }

    private MiningRunRecord mapRunRecord(java.sql.ResultSet rs) throws java.sql.SQLException {
        Timestamp started = rs.getTimestamp("started_at");
        Timestamp finished = rs.getTimestamp("finished_at");
        long rawCreatedBy = rs.getLong("created_by");
        Long createdBy = rs.wasNull() ? null : rawCreatedBy;

        return new MiningRunRecord(
                rs.getLong("id"),
                MiningModelType.fromCode(rs.getInt("model_type")),
                rs.getString("algorithm_name"),
                MiningDataOrigin.fromCode(rs.getInt("data_origin")),
                rs.getString("parameters_json"),
                rs.getString("metrics_json"),
                rs.getInt("record_count"),
                MiningRunStatus.fromCode(rs.getInt("status")),
                rs.getInt("is_active") == 1,
                rs.getString("note"),
                started != null ? started.toInstant() : null,
                finished != null ? finished.toInstant() : null,
                createdBy
        );
    }

    // Records
    public record CatalogProductRow(Long id, String name, String code, long price, String specificationJson, Long categoryId, String categoryName) {}
    public record CustomerRfmRow(Long userId, String username, String fullName, int recencyDays, int frequency, long monetary) {}
    public record ProductBrief(Long id, String name, String code, String categoryName) {}
    public record MiningRunRecord(Long id, MiningModelType modelType, String algorithmName, MiningDataOrigin dataOrigin,
                                  String parametersJson, String metricsJson, int recordCount, MiningRunStatus status,
                                  boolean active, String note, Instant startedAt, Instant finishedAt, Long createdBy) {}
    public record ProductClusterInsertRow(Long productId, int clusterId, String clusterLabel, long priceVnd, double specScore, double silhouetteSample) {}
    public record AssociationRuleInsertRow(String antecedentIdsJson, String consequentIdsJson, double support, double confidence, double lift, int occurrenceCount) {}
    public record SequentialPatternInsertRow(SequenceGranularity granularity, String sequenceJson, int supportCount, double supportRatio) {}
    public record CustomerClusterInsertRow(Long userId, int clusterId, String clusterLabel, int recencyDays, int frequency, long monetary, double silhouetteSample) {}
    public record ProductClusterRow(Long productId, int clusterId, String clusterLabel, long priceVnd, double specScore, double silhouetteSample) {}
    public record ProductClusterItemDetailRow(Long productId, String productName, String productCode, String categoryName,
                                              int clusterId, String clusterLabel, long priceVnd, double specScore, double silhouetteSample) {}
    public record AssociationRuleRow(Long id, Long runId, String antecedentIdsJson, String consequentIdsJson, double support, double confidence, double lift, int occurrenceCount) {}
    public record SequentialPatternRow(Long id, Long runId, SequenceGranularity granularity, String sequenceJson, int supportCount, double supportRatio) {}
    public record CustomerClusterDetailRow(Long userId, String username, String fullName, int clusterId, String clusterLabel, int recencyDays, int frequency, long monetary, double silhouetteSample) {}
}
