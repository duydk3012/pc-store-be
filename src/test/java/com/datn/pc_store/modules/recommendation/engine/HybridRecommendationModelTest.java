package com.datn.pc_store.modules.recommendation.engine;

import com.datn.pc_store.modules.product.enums.ProductType;
import com.datn.pc_store.modules.recommendation.dto.RecommendedProductResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class HybridRecommendationModelTest {

    private HybridRecommendationModel model;

    @BeforeEach
    void setUp() {
        List<ProductFeatureRecord> products = List.of(
                // CPUs (10002, parent 10001)
                product(1L, "CPU AMD Ryzen 7 7800X3D (Socket AM5)", 11_000_000L,
                        """
                        {"category_type":"CPU","brand":"AMD","socket":"AM5","ram_type":"DDR5","cores":8}
                        """, 30001L, "AMD", 10002L, "CPU", 10001L, 5, 4.9, 10, 12),
                product(2L, "CPU AMD Ryzen 5 7600X (Socket AM5)", 6_500_000L,
                        """
                        {"category_type":"CPU","brand":"AMD","socket":"AM5","ram_type":"DDR5","cores":6}
                        """, 30001L, "AMD", 10002L, "CPU", 10001L, 5, 4.7, 5, 6),
                product(3L, "CPU Intel Core i7-14700K (Socket LGA1700)", 10_500_000L,
                        """
                        {"category_type":"CPU","brand":"Intel","socket":"LGA1700","ram_type":"DDR5/DDR4","cores":20}
                        """, 10001L, "Intel", 10002L, "CPU", 10001L, 5, 4.8, 8, 9),
                product(4L, "CPU AMD Ryzen 9 9950X Hết Hàng (Socket AM5)", 16_000_000L,
                        """
                        {"category_type":"CPU","brand":"AMD","socket":"AM5","ram_type":"DDR5","cores":16}
                        """, 30001L, "AMD", 10002L, "CPU", 10001L, 0, 5.0, 2, 1),

                // Mainboards (10003, parent 10001)
                product(10L, "Mainboard ASUS B650M-PLUS (Socket AM5, DDR5)", 4_500_000L,
                        """
                        {"category_type":"MAINBOARD","brand":"ASUS","socket":"AM5","ram_type":"DDR5","form_factor":"Micro ATX"}
                        """, 10005L, "ASUS", 10003L, "Mainboard", 10001L, 5, 4.8, 6, 8),
                product(11L, "Mainboard MSI Z790 GAMING (Socket LGA1700, DDR5)", 6_200_000L,
                        """
                        {"category_type":"MAINBOARD","brand":"MSI","socket":"LGA1700","ram_type":"DDR5","form_factor":"ATX"}
                        """, 10002L, "MSI", 10003L, "Mainboard", 10001L, 5, 4.6, 5, 7),

                // RAM (10004, parent 10001)
                product(20L, "RAM Corsair Vengeance 32GB DDR5 6000MHz", 3_100_000L,
                        """
                        {"category_type":"RAM","brand":"Corsair","ram_type":"DDR5","capacity_gb":32,"speed_mhz":6000}
                        """, 10006L, "Corsair", 10004L, "RAM", 10001L, 5, 4.8, 9, 14),
                product(21L, "RAM Kingston Fury 16GB DDR4 3200MHz", 1_100_000L,
                        """
                        {"category_type":"RAM","brand":"Kingston","ram_type":"DDR4","capacity_gb":16,"speed_mhz":3200}
                        """, 10003L, "Kingston", 10004L, "RAM", 10001L, 5, 4.5, 4, 10),

                // GPU & PSU (10006 & 30001, parent 10001)
                product(30L, "Card màn hình ASUS RTX 4080 Super 16GB", 29_000_000L,
                        """
                        {"category_type":"GPU","brand":"ASUS","chipset":"GeForce RTX 4080","vram_gb":16,"recommended_psu_w":850}
                        """, 10005L, "ASUS", 10006L, "Card đồ họa", 10001L, 5, 4.9, 6, 7),
                product(40L, "Nguồn Corsair RM850e 850W 80 Plus Gold", 3_200_000L,
                        """
                        {"category_type":"PSU","brand":"Corsair","wattage":850,"efficiency":"80 Plus GOLD"}
                        """, 10006L, "Corsair", 30001L, "Nguồn máy tính", 10001L, 5, 4.8, 5, 8),
                product(41L, "Nguồn Corsair CV550 550W 80 Plus Bronze", 1_300_000L,
                        """
                        {"category_type":"PSU","brand":"Corsair","wattage":550,"efficiency":"80 Plus BRONZE"}
                        """, 10006L, "Corsair", 30001L, "Nguồn máy tính", 10001L, 5, 4.3, 3, 5),

                // Laptops & Peripherals (30007, 30008, 30005, 30006)
                product(50L, "Laptop ASUS ROG Strix Gaming RTX 4070", 42_000_000L,
                        """
                        {"category_type":"LAPTOP","segment":"gaming","brand":"ASUS","cpu_brand":"Intel","ram_gb":16,"gpu_type":"dedicated"}
                        """, 10005L, "ASUS", 30007L, "Laptop Gaming", 10008L, 5, 4.8, 7, 9),
                product(51L, "Laptop Lenovo Legion Slim 5 Gaming RTX 4060 (Cold-Start)", 38_000_000L,
                        """
                        {"category_type":"LAPTOP","segment":"gaming","brand":"Lenovo","cpu_brand":"AMD","ram_gb":16,"gpu_type":"dedicated"}
                        """, 10008L, "Lenovo", 30007L, "Laptop Gaming", 10008L, 5, 0.0, 0, 0),
                product(52L, "Laptop Dell Inspiron 14 Văn phòng", 15_500_000L,
                        """
                        {"category_type":"LAPTOP","segment":"office","brand":"Dell","cpu_brand":"Intel","ram_gb":16,"gpu_type":"integrated"}
                        """, 10009L, "Dell", 30008L, "Laptop Văn phòng", 10008L, 5, 4.6, 5, 8),
                product(60L, "Chuột Logitech G Pro X Superlight Wireless", 2_900_000L,
                        """
                        {"category_type":"MOUSE","brand":"Logitech","connection_type":"Wireless","max_dpi":25600}
                        """, 10007L, "Logitech", 30005L, "Chuột máy tính", 10007L, 5, 4.9, 12, 20),
                product(61L, "Tai nghe HyperX Cloud III Wireless Gaming", 2_600_000L,
                        """
                        {"category_type":"HEADPHONES","brand":"HyperX","wireless":true,"microphone":true}
                        """, 30012L, "HyperX", 30006L, "Tai nghe", 10007L, 5, 4.7, 8, 15)
        );

        Map<Long, Set<Long>> baskets = Map.of(
                1001L, Set.of(1L, 10L, 20L, 30L, 40L),
                1002L, Set.of(1L, 10L, 20L),
                1003L, Set.of(2L, 10L, 20L),
                1004L, Set.of(3L, 11L, 20L),
                1005L, Set.of(50L, 60L, 61L),
                1006L, Set.of(50L, 60L, 61L)
        );

        model = HybridRecommendationModel.build(products, baskets, 6, new ObjectMapper());
    }

    @Test
    @DisplayName("Similar products: ưu tiên CPU cùng Socket AM5 và tự động loại bỏ sản phẩm hết hàng")
    void recommendSimilar_prioritizesMatchingSpecsAndExcludesOutOfStock() {
        List<RecommendedProductResponse> recs = model.recommendSimilar(1L, 5);

        assertThat(recs).isNotEmpty();
        assertThat(recs).extracting(RecommendedProductResponse::getId)
                .doesNotContain(1L, 4L); // Không chứa chính nó và SP hết hàng (stock=0)
        assertThat(recs.get(0).getId()).isEqualTo(2L); // CPU AM5 tương đồng hơn CPU LGA1700
        assertThat(recs.get(0).getStrategy()).isEqualTo("CONTENT_SIMILARITY");
    }

    @Test
    @DisplayName("Similar products hoạt động chuẩn trên sản phẩm Cold-Start (0 đơn, 0 đánh giá)")
    void recommendSimilar_worksOnColdStartItem() {
        List<RecommendedProductResponse> recs = model.recommendSimilar(51L, 3);

        assertThat(recs).isNotEmpty();
        assertThat(recs.get(0).getId()).isEqualTo(50L); // Gợi ý Laptop Gaming khác trước Laptop Văn phòng
    }

    @Test
    @DisplayName("Bought-Together lọc cứng tương thích Socket & DDR: xem CPU AM5 không bao giờ gợi ý Mainboard LGA1700 hay RAM DDR4")
    void recommendBoughtTogether_enforcesSocketAndRamCompatibility() {
        List<RecommendedProductResponse> recs = model.recommendBoughtTogether(1L, 6);
        List<Long> ids = recs.stream().map(RecommendedProductResponse::getId).toList();

        assertThat(ids).contains(10L, 20L);        // Mainboard AM5 + RAM DDR5
        assertThat(ids).doesNotContain(11L, 21L);  // Loại Mainboard LGA1700 + RAM DDR4
        assertThat(recs.get(0).getReason()).contains("AM5");
    }

    @Test
    @DisplayName("Bought-Together kiểm tra công suất nguồn PSU >= recommended_psu_w của GPU")
    void recommendBoughtTogether_enforcesPsuWattageForGpu() {
        List<RecommendedProductResponse> recs = model.recommendBoughtTogether(30L, 6);
        List<Long> ids = recs.stream().map(RecommendedProductResponse::getId).toList();

        assertThat(ids).contains(40L);      // PSU 850W đạt chuẩn >= 850W
        assertThat(ids).doesNotContain(41L); // Loại PSU 550W thiếu công suất
    }

    @Test
    @DisplayName("Personalized For-You: loại SP đã mua và ưu tiên nhóm sản phẩm phù hợp persona")
    void recommendForUser_personalizesAndExcludesPurchased() {
        // User đã mua Laptop Gaming 50L -> kỳ vọng gợi ý Chuột 60L, Tai nghe 61L, Laptop Gaming 51L và KHÔNG chứa 50L
        List<RecommendedProductResponse> recs = model.recommendForUser(
                Map.of(50L, 3.0),
                Set.of(50L),
                4
        );

        assertThat(recs).isNotEmpty();
        assertThat(recs).extracting(RecommendedProductResponse::getId)
                .doesNotContain(50L)
                .contains(60L, 61L);
        assertThat(recs.get(0).getStrategy()).isEqualTo("PERSONALIZED_HYBRID");
    }

    @Test
    @DisplayName("Cold-Start User (chưa có tương tác): tự động fallback sang COLD_START_TRENDING")
    void recommendForUser_fallsBackToTrendingForColdStartUser() {
        List<RecommendedProductResponse> recs = model.recommendForUser(Map.of(), Set.of(), 5);

        assertThat(recs).isNotEmpty();
        assertThat(recs).allMatch(r -> "COLD_START_TRENDING".equals(r.getStrategy()));
        assertThat(recs).allMatch(r -> r.getAvailableStock() > 0);
    }

    @Test
    @DisplayName("Trending hỗ trợ lọc theo danh mục cha (Linh kiện 10001) và không chứa sản phẩm hết hàng")
    void recommendTrending_filtersByParentCategory() {
        List<RecommendedProductResponse> recs = model.recommendTrending(5, 10001L, "TRENDING_POPULAR");

        assertThat(recs).isNotEmpty();
        assertThat(recs).extracting(RecommendedProductResponse::getId)
                .doesNotContain(4L, 50L, 60L);
    }

    private ProductFeatureRecord product(
            Long id, String name, Long price, String specJson,
            Long brandId, String brandName,
            Long primCatId, String primCatName, Long parentCatId,
            int stock, double avgRating, int reviewCount, int soldCount
    ) {
        Set<Long> allCats = parentCatId != null ? Set.of(primCatId, parentCatId) : Set.of(primCatId);
        return new ProductFeatureRecord(
                id, name, "CODE-" + id, "slug-" + id, price, "https://img/" + id + ".jpg",
                specJson, ProductType.OTHER, brandId, brandName,
                primCatId, primCatName, parentCatId, allCats,
                stock, avgRating, reviewCount, soldCount
        );
    }
}
