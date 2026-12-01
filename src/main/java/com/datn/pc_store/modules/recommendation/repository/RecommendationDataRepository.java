package com.datn.pc_store.modules.recommendation.repository;

import com.datn.pc_store.modules.product.enums.ProductType;
import com.datn.pc_store.modules.recommendation.engine.ProductFeatureRecord;
import lombok.RequiredArgsConstructor;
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
 * Truy vấn đọc trực tiếp dữ liệu thật từ các bảng catalog, tồn kho, đơn hàng,
 * đánh giá, yêu thích và giỏ hàng phục vụ huấn luyện mô hình gợi ý trong bộ nhớ.
 */
@Repository
@RequiredArgsConstructor
public class RecommendationDataRepository {

    private final JdbcTemplate jdbcTemplate;

    public List<ProductFeatureRecord> loadActiveProducts() {
        // 1. Lấy tất cả liên kết danh mục của sản phẩm (để hỗ trợ lọc cả danh mục cha và con)
        Map<Long, Set<Long>> allCategoriesByProduct = new HashMap<>();
        jdbcTemplate.query(
                "SELECT product_id, category_id FROM category_products",
                rs -> {
                    long pid = rs.getLong("product_id");
                    long cid = rs.getLong("category_id");
                    allCategoriesByProduct.computeIfAbsent(pid, k -> new HashSet<>()).add(cid);
                }
        );

        // 2. Lấy số lượng serial IN_STOCK (status = 2, is_terminated = 0)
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

        // 3. Lấy số lượng đang giữ chỗ (đơn PENDING/CONFIRMED chưa gán serial) - đồng nhất với ProductStockService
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

        // 4. Lấy thống kê đánh giá trung bình & số lượt đánh giá
        Map<Long, double[]> ratingStatsMap = new HashMap<>();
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

        // 5. Lấy tổng số lượng đã bán thành công (orders.status = 4 COMPLETED)
        Map<Long, Integer> soldMap = new HashMap<>();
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

        // 6. Nạp danh sách sản phẩm ACTIVE chưa xóa kèm thông tin thương hiệu & danh mục chính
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
                    int inStock = inStockMap.getOrDefault(pid, 0);
                    int reserved = reservedMap.getOrDefault(pid, 0);
                    int availableStock = Math.max(0, inStock - reserved);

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

                    int pTypeCode = rs.getInt("product_type");
                    ProductType productType = pTypeCode == 1 ? ProductType.PC : ProductType.OTHER;

                    Set<Long> catIds = allCategoriesByProduct.getOrDefault(pid, Set.of());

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
                            catIds,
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
     * Nạp giỏ sản phẩm của các đơn hàng hoàn tất (orders.status = 4) phục vụ tính Co-Purchase.
     */
    public Map<Long, Set<Long>> loadCompletedOrderBaskets() {
        Map<Long, Set<Long>> baskets = new LinkedHashMap<>();
        jdbcTemplate.query(
                """
                SELECT o.id AS order_id, oi.product_id
                FROM orders o
                JOIN order_items oi ON oi.order_id = o.id
                WHERE o.status = 4
                """,
                rs -> {
                    long orderId = rs.getLong("order_id");
                    long productId = rs.getLong("product_id");
                    baskets.computeIfAbsent(orderId, k -> new HashSet<>()).add(productId);
                }
        );
        return baskets;
    }

    /**
     * Đếm số lượng khách hàng đã có ít nhất 1 tương tác (mua hàng, giỏ hàng, yêu thích hoặc đánh giá).
     */
    public int countWarmUsers() {
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(DISTINCT uid) FROM (
                    SELECT user_id AS uid FROM orders WHERE status = 4
                    UNION
                    SELECT customer_id AS uid FROM product_favorites
                    UNION
                    SELECT customer_id AS uid FROM carts WHERE quantity > 0
                    UNION
                    SELECT customer_id AS uid FROM product_reviews WHERE rating >= 4
                ) t
                """,
                Integer.class
        );
        return count != null ? count : 0;
    }

    /**
     * Nạp hồ sơ tương tác có trọng số cho một khách hàng cụ thể:
     * - Đã mua thành công (status = 4): +3.0
     * - Đang có trong giỏ hàng:         +2.0
     * - Yêu thích (favorites):          +1.5
     * - Đánh giá tích cực (>= 4 sao):   +1.0
     */
    public UserInteractionProfile loadUserInteractionProfile(Long userId) {
        Map<Long, Double> weights = new HashMap<>();
        Set<Long> purchasedProductIds = new HashSet<>();

        // 1. Đã mua thành công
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

        // 2. Đang có trong giỏ hàng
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

        return new UserInteractionProfile(weights, purchasedProductIds);
    }

    public record UserInteractionProfile(
            Map<Long, Double> interactionWeights,
            Set<Long> purchasedProductIds
    ) {
    }
}
