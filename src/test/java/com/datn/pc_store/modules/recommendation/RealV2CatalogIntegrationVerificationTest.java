package com.datn.pc_store.modules.recommendation;

import com.datn.pc_store.common.util.HardwareSpecParser;
import com.datn.pc_store.modules.mining.config.MiningProperties;
import com.datn.pc_store.modules.mining.enums.MiningDataOrigin;
import com.datn.pc_store.modules.mining.enums.MiningModelType;
import com.datn.pc_store.modules.mining.enums.MiningRunStatus;
import com.datn.pc_store.modules.mining.repository.MiningRepository;
import com.datn.pc_store.modules.mining.service.ProductClusteringService;
import com.datn.pc_store.modules.product.enums.ProductType;
import com.datn.pc_store.modules.recommendation.dto.RecommendedProductResponse;
import com.datn.pc_store.modules.recommendation.engine.HybridRecommendationModel;
import com.datn.pc_store.modules.recommendation.engine.ProductFeatureRecord;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Kiểm thử tích hợp trực tiếp trên bộ dữ liệu thật V2__seed_catalog.sql (2,963 sản phẩm NguyenCongPC)
 * và V3__seed_user_behavior_demo.sql (469 sản phẩm có tồn kho serial, giỏ hàng mẫu) mà không cần Docker/DB ngoài.
 */
class RealV2CatalogIntegrationVerificationTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    @DisplayName("Chạy thật SPMF AlgoKMeans + Unified Hybrid Recommendation trên toàn bộ 2,963 sản phẩm NguyenCongPC từ V2 & V3")
    @SuppressWarnings("unchecked")
    void verifiesFullPipelineOnRealV2CatalogAndV3Inventory() throws Exception {
        Path v2Path = Path.of("src/main/resources/db/migration/V2__seed_catalog.sql");
        Path v3Path = Path.of("src/main/resources/db/migration/V3__seed_user_behavior_demo.sql");
        assertThat(Files.exists(v2Path)).isTrue();
        assertThat(Files.exists(v3Path)).isTrue();

        String v2Sql = Files.readString(v2Path, StandardCharsets.UTF_8);
        String v3Sql = Files.readString(v3Path, StandardCharsets.UTF_8);

        // 1. Parse Master Data V2: categories, brands, category_products, products
        Map<Long, String> categoryNames = new HashMap<>();
        Map<Long, Long> categoryParents = new HashMap<>();
        for (List<String> row : parseTableTuples(v2Sql, "categories")) {
            long id = Long.parseLong(row.get(0));
            categoryNames.put(id, row.get(1));
            categoryParents.put(id, row.get(5) != null ? Long.parseLong(row.get(5)) : null);
        }

        Map<Long, String> brandNames = new HashMap<>();
        for (List<String> row : parseTableTuples(v2Sql, "brands")) {
            brandNames.put(Long.parseLong(row.get(0)), row.get(1));
        }

        Map<Long, Long> primaryCategoryByProd = new HashMap<>();
        Map<Long, Set<Long>> allCategoriesByProd = new HashMap<>();
        for (List<String> row : parseTableTuples(v2Sql, "category_products")) {
            long pid = Long.parseLong(row.get(1));
            long cid = Long.parseLong(row.get(2));
            boolean isPrimary = "1".equals(row.get(3));
            allCategoriesByProd.computeIfAbsent(pid, k -> new HashSet<>()).add(cid);
            if (isPrimary) {
                primaryCategoryByProd.put(pid, cid);
            }
        }

        // 2. Parse tồn kho serial & đặt giữ chỗ đơn PENDING/CONFIRMED + giỏ hàng customer06 từ V3
        Map<Long, Integer> inStockMap = new HashMap<>();
        for (List<String> row : parseTableTuples(v3Sql, "product_serials")) {
            long pid = Long.parseLong(row.get(1));
            int status = Integer.parseInt(row.get(4));
            int isTerminated = Integer.parseInt(row.get(5));
            if (status == 2 && isTerminated == 0) {
                inStockMap.merge(pid, 1, Integer::sum);
            }
        }

        Set<Long> activeReservedOrderIds = new HashSet<>();
        for (List<String> row : parseTableTuples(v3Sql, "orders")) {
            long oid = Long.parseLong(row.get(0));
            int status = Integer.parseInt(row.get(7));
            if (status == 0 || status == 1) {
                activeReservedOrderIds.add(oid);
            }
        }
        Map<Long, Integer> assignedSerialsByOrderItem = new HashMap<>();
        for (List<String> row : parseTableTuples(v3Sql, "order_item_serial")) {
            long oiId = Long.parseLong(row.get(1));
            assignedSerialsByOrderItem.merge(oiId, 1, Integer::sum);
        }
        Map<Long, Integer> reservedMap = new HashMap<>();
        for (List<String> row : parseTableTuples(v3Sql, "order_items")) {
            long oiId = Long.parseLong(row.get(0));
            long oid = Long.parseLong(row.get(1));
            long pid = Long.parseLong(row.get(2));
            int qty = Integer.parseInt(row.get(3));
            if (activeReservedOrderIds.contains(oid)) {
                int unassigned = Math.max(0, qty - assignedSerialsByOrderItem.getOrDefault(oiId, 0));
                if (unassigned > 0) {
                    reservedMap.merge(pid, unassigned, Integer::sum);
                }
            }
        }

        Long customer06CartId = null;
        for (List<String> row : parseTableTuples(v3Sql, "carts")) {
            if ("10016".equals(row.get(1))) {
                customer06CartId = Long.parseLong(row.get(0));
                break;
            }
        }
        assertThat(customer06CartId).isNotNull();
        List<Long> customer06CartProductIds = new ArrayList<>();
        for (List<String> row : parseTableTuples(v3Sql, "cart_items")) {
            if (customer06CartId.equals(Long.parseLong(row.get(1)))) {
                customer06CartProductIds.add(Long.parseLong(row.get(2)));
            }
        }
        assertThat(customer06CartProductIds).isNotEmpty();

        // 3. Parse toàn bộ 2,963 sản phẩm từ V2
        List<ProductFeatureRecord> allProducts = new ArrayList<>();
        List<MiningRepository.CatalogProductRow> clusterableRows = new ArrayList<>();
        for (List<String> row : parseTableTuples(v2Sql, "products")) {
            long pid = Long.parseLong(row.get(0));
            String name = row.get(1);
            String code = row.get(2);
            Long price = row.get(3) != null ? Long.parseLong(row.get(3)) : null;
            String spec = row.get(5);
            ProductType pType = "1".equals(row.get(6)) ? ProductType.PC : ProductType.OTHER;
            int status = Integer.parseInt(row.get(7));
            String slug = row.get(8);
            String imageUrl = row.get(9);
            Long brandId = row.get(10) != null ? Long.parseLong(row.get(10)) : null;
            int isDeleted = Integer.parseInt(row.get(11));

            if (isDeleted != 0 || status != 1) {
                continue;
            }

            Long primCatId = primaryCategoryByProd.get(pid);
            String primCatName = primCatId != null ? categoryNames.get(primCatId) : null;
            Long parentCatId = primCatId != null ? categoryParents.get(primCatId) : null;
            int availStock = Math.max(0, inStockMap.getOrDefault(pid, 0) - reservedMap.getOrDefault(pid, 0));

            allProducts.add(new ProductFeatureRecord(
                    pid, name, code, slug, price, imageUrl, spec, pType,
                    brandId, brandId != null ? brandNames.get(brandId) : null,
                    primCatId, primCatName, parentCatId,
                    allCategoriesByProd.getOrDefault(pid, Set.of()),
                    availStock, 0.0, 0, 0
            ));

            if (price != null && price >= 50_000L) {
                clusterableRows.add(new MiningRepository.CatalogProductRow(
                        pid, name, code, price, spec, primCatId,
                        primCatName != null ? primCatName : "Khác"
                ));
            }
        }

        assertThat(allProducts).hasSize(2963);
        assertThat(clusterableRows).hasSize(2831);

        // 4. Kiểm chứng Thuật toán 3: SPMF AlgoKMeans phân cụm 2,827 sản phẩm thật giá >= 50,000đ
        MiningRepository mockMiningRepo = mock(MiningRepository.class);
        MiningProperties miningProps = new MiningProperties();
        ProductClusteringService clusteringService = new ProductClusteringService(mockMiningRepo, miningProps, MAPPER);

        when(mockMiningRepo.insertRun(eq(MiningModelType.PRODUCT_CLUSTERING), anyString(), eq(MiningDataOrigin.REAL), anyString(), any()))
                .thenReturn(1L);
        when(mockMiningRepo.loadCatalogProductsForClustering(miningProps.getMinClusterPriceVnd()))
                .thenReturn(clusterableRows);

        Long runId = clusteringService.execute(4, true, 10001L);
        assertThat(runId).isEqualTo(1L);

        ArgumentCaptor<List<MiningRepository.ProductClusterInsertRow>> clusterCaptor = ArgumentCaptor.forClass(List.class);
        verify(mockMiningRepo).batchInsertProductClusters(eq(1L), clusterCaptor.capture());

        ArgumentCaptor<String> metricsCaptor = ArgumentCaptor.forClass(String.class);
        verify(mockMiningRepo).finishRun(eq(1L), eq(MiningRunStatus.SUCCESS), eq(clusterableRows.size()), metricsCaptor.capture(), anyString());

        List<MiningRepository.ProductClusterInsertRow> clusteredRows = clusterCaptor.getValue();
        assertThat(clusteredRows).hasSize(2831);

        JsonNode metricsNode = MAPPER.readTree(metricsCaptor.getValue());
        double globalSil = metricsNode.get("globalSilhouetteScore").asDouble();
        assertThat(globalSil).isGreaterThan(0.20);

        Map<Integer, List<MiningRepository.ProductClusterInsertRow>> byCluster = new LinkedHashMap<>();
        Map<Long, String> clusterLabelByProd = new HashMap<>();
        for (MiningRepository.ProductClusterInsertRow r : clusteredRows) {
            byCluster.computeIfAbsent(r.clusterId(), k -> new ArrayList<>()).add(r);
            clusterLabelByProd.put(r.productId(), r.clusterLabel());
        }
        assertThat(byCluster).hasSize(4);

        System.out.println("=== [SPMF PRODUCT_CLUSTERING - REAL NGUYENCONGPC CATALOG] ===");
        System.out.println("Metrics JSON: " + metricsCaptor.getValue());
        byCluster.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(e -> {
                    List<MiningRepository.ProductClusterInsertRow> list = e.getValue();
                    long minP = list.stream().mapToLong(MiningRepository.ProductClusterInsertRow::priceVnd).min().orElse(0L);
                    long maxP = list.stream().mapToLong(MiningRepository.ProductClusterInsertRow::priceVnd).max().orElse(0L);
                    long avgP = Math.round(list.stream().mapToLong(MiningRepository.ProductClusterInsertRow::priceVnd).average().orElse(0.0));
                    double avgSpec = list.stream().mapToDouble(MiningRepository.ProductClusterInsertRow::specScore).average().orElse(0.0);
                    double avgSil = list.stream().mapToDouble(MiningRepository.ProductClusterInsertRow::silhouetteSample).average().orElse(0.0);
                    System.out.printf(Locale.US, "  [%d] %s: %d SP | min=%,dd avg=%,dd max=%,dd | avgSpec=%.2f | avgSil=%.4f%n",
                            e.getKey(), list.get(0).clusterLabel(), list.size(), minP, avgP, maxP, avgSpec, avgSil);
                });

        // 5. Kiểm chứng Thuật toán 1, 2, 4: Build Unified HybridRecommendationModel trên 2,963 sản phẩm + 2,827 nhãn cụm SPMF
        HybridRecommendationModel model = HybridRecommendationModel.buildUnified(
                allProducts,
                Map.of(),
                clusterLabelByProd,
                List.of(),
                "NONE",
                0,
                0,
                MAPPER
        );

        assertThat(model.getIndexedProductCount()).isEqualTo(2963);
        assertThat(model.getInStockProductCount()).isEqualTo(469);
        assertThat(model.getActiveProductClusterCount()).isEqualTo(2831);
        assertThat(model.getAdaptiveMiningAlpha()).isEqualTo(0.0);

        Map<Long, ProductFeatureRecord> prodById = new HashMap<>();
        for (ProductFeatureRecord p : allProducts) {
            prodById.put(p.id(), p);
        }

        // 5a. /similar/{id} cho Laptop Gaming (3L), CPU AM5 (260L) và Thiết bị mạng chưa có serial (2863L)
        List<RecommendedProductResponse> simLaptop = model.recommendSimilar(3L, 5);
        List<RecommendedProductResponse> simCpu = model.recommendSimilar(260L, 5);
        List<RecommendedProductResponse> simNetworkFallback = model.recommendSimilar(2863L, 5);
        assertThat(simLaptop).hasSize(5).allMatch(r -> r.getAvailableStock() > 0 && !r.getId().equals(3L));
        assertThat(simCpu).hasSize(5).allMatch(r -> r.getAvailableStock() > 0 && !r.getId().equals(260L));
        assertThat(simNetworkFallback).isNotEmpty().allMatch(r -> r.getAvailableStock() > 0);

        // 5b. /bought-together/{id}: CPU AM5 (260L), Mainboard ATX LGA1700 DDR4 (344L), VGA RTX 5060 (790L)
        List<RecommendedProductResponse> btCpu = model.recommendBoughtTogether(260L, 10);
        assertThat(btCpu).isNotEmpty();
        for (RecommendedProductResponse r : btCpu) {
            ProductFeatureRecord cand = prodById.get(r.getId());
            HardwareSpecParser.ParsedSpec cs = HardwareSpecParser.parse(cand.specificationJson(), cand.name(), MAPPER);
            if (Long.valueOf(10010L).equals(cand.primaryCategoryId()) && cs.socket() != null) {
                assertThat(cs.socket()).isEqualTo("AM5");
            }
            if (Long.valueOf(10011L).equals(cand.primaryCategoryId())) {
                assertThat(cs.ramFormFactor()).isNotEqualTo("SODIMM");
                if (cs.ramType() != null) assertThat(cs.ramType()).contains("DDR5");
            }
            if (Long.valueOf(10018L).equals(cand.primaryCategoryId()) || Long.valueOf(10019L).equals(cand.primaryCategoryId())) {
                if (!cs.coolerSupportedSockets().isEmpty()) {
                    assertThat(cs.coolerSupportedSockets()).contains("AM5");
                }
            }
        }

        List<RecommendedProductResponse> btBoard = model.recommendBoughtTogether(344L, 10);
        assertThat(btBoard).isNotEmpty();
        for (RecommendedProductResponse r : btBoard) {
            ProductFeatureRecord cand = prodById.get(r.getId());
            HardwareSpecParser.ParsedSpec cs = HardwareSpecParser.parse(cand.specificationJson(), cand.name(), MAPPER);
            if (Long.valueOf(10016L).equals(cand.primaryCategoryId()) && !cs.caseSupportedBoardFormFactors().isEmpty()) {
                assertThat(cs.caseSupportedBoardFormFactors()).contains("ATX");
            }
            if (Long.valueOf(10011L).equals(cand.primaryCategoryId())) {
                assertThat(cs.ramFormFactor()).isNotEqualTo("SODIMM");
                if (cs.ramType() != null) assertThat(cs.ramType()).contains("DDR4");
            }
        }

        List<RecommendedProductResponse> btGpu = model.recommendBoughtTogether(790L, 10);
        assertThat(btGpu).isNotEmpty();
        HardwareSpecParser.ParsedSpec gpu790Spec = HardwareSpecParser.parse(prodById.get(790L).specificationJson(), prodById.get(790L).name(), MAPPER);
        for (RecommendedProductResponse r : btGpu) {
            ProductFeatureRecord cand = prodById.get(r.getId());
            HardwareSpecParser.ParsedSpec cs = HardwareSpecParser.parse(cand.specificationJson(), cand.name(), MAPPER);
            if (Long.valueOf(10015L).equals(cand.primaryCategoryId())
                    && cs.psuWattage() != null && gpu790Spec.recommendedPsuWattage() != null) {
                assertThat(cs.psuWattage()).isGreaterThanOrEqualTo(gpu790Spec.recommendedPsuWattage());
            }
        }

        // 5c. /for-cart (giỏ hàng thật của customer06 trong V3) & /trending
        List<RecommendedProductResponse> forCart = model.recommendForCart(customer06CartProductIds, 6);
        assertThat(forCart).isNotEmpty().allMatch(r -> "CART_COMPANION_COMPATIBLE".equals(r.getStrategy()) && r.getAvailableStock() > 0);

        List<RecommendedProductResponse> trendingAll = model.recommendTrending(8, null, "TRENDING_POPULAR");
        List<RecommendedProductResponse> trendingComponents = model.recommendTrending(6, 10028L, "TRENDING_POPULAR");
        assertThat(trendingAll).hasSize(8).allMatch(r -> r.getAvailableStock() > 0);
        assertThat(trendingComponents).hasSize(6).allMatch(r -> r.getAvailableStock() > 0);

        // In báo cáo chi tiết các chỉ số thực tế để đối chiếu tài liệu
        System.out.println("=== [UNIFIED RECOMMENDATION MODEL STATUS ON V2+V3] ===");
        System.out.printf(Locale.US, "indexedProducts=%d, inStockProducts=%d, vocabularySize=%d, activeProductClusters=%d, buildTimeMs=%d%n",
                model.getIndexedProductCount(), model.getInStockProductCount(), model.getVocabularySize(),
                model.getActiveProductClusterCount(), model.getBuildTimeMs());
        System.out.println("Customer06 cart IDs: " + customer06CartProductIds);
        System.out.println("Sample /for-cart -> " + forCart.stream().map(r -> r.getId() + ":" + r.getPrimaryCategoryName() + " [" + r.getReason() + "]").toList());
        System.out.println("Sample /bought-together/260 (CPU AM5) -> " + btCpu.stream().limit(5).map(r -> r.getId() + ":" + r.getName() + " [" + r.getReason() + "]").toList());
        System.out.println("Sample /bought-together/790 (VGA RTX 5060) -> " + btGpu.stream().limit(5).map(r -> r.getId() + ":" + r.getName() + " [" + r.getReason() + "]").toList());
        System.out.println("Sample /trending (top 5) -> " + trendingAll.stream().limit(5).map(r -> r.getId() + ":" + r.getPrimaryCategoryName() + " score=" + r.getScore()).toList());
    }

    /**
     * Trình phân tích cú pháp SQL INSERT VALUES an toàn với chuỗi chứa dấu nháy đơn escape và xuống dòng.
     */
    private static List<List<String>> parseTableTuples(String sql, String tableName) {
        List<List<String>> result = new ArrayList<>();
        String marker1 = "INSERT INTO `" + tableName + "`";
        String marker2 = "INSERT INTO " + tableName + " ";
        int idx = 0;
        int n = sql.length();

        while (idx < n) {
            int p1 = sql.indexOf(marker1, idx);
            int p2 = sql.indexOf(marker2, idx);
            int pos;
            if (p1 == -1 && p2 == -1) break;
            if (p1 == -1) pos = p2;
            else if (p2 == -1) pos = p1;
            else pos = Math.min(p1, p2);

            int valuesPos = sql.indexOf("VALUES", pos);
            if (valuesPos == -1) break;
            int cur = valuesPos + 6;

            while (cur < n) {
                while (cur < n && (Character.isWhitespace(sql.charAt(cur)) || sql.charAt(cur) == ',')) {
                    cur++;
                }
                if (cur >= n || sql.charAt(cur) == ';') {
                    cur++;
                    break;
                }
                if (sql.charAt(cur) != '(') {
                    break;
                }
                cur++; // skip '('
                List<String> fields = new ArrayList<>();
                while (cur < n) {
                    while (cur < n && Character.isWhitespace(sql.charAt(cur))) cur++;
                    if (cur >= n) break;

                    if (sql.charAt(cur) == '\'') {
                        cur++;
                        StringBuilder sb = new StringBuilder();
                        while (cur < n) {
                            char ch = sql.charAt(cur);
                            if (ch == '\\' && cur + 1 < n) {
                                char nx = sql.charAt(cur + 1);
                                switch (nx) {
                                    case 'n' -> sb.append('\n');
                                    case 'r' -> sb.append('\r');
                                    case 't' -> sb.append('\t');
                                    default -> sb.append(nx);
                                }
                                cur += 2;
                            } else if (ch == '\'') {
                                if (cur + 1 < n && sql.charAt(cur + 1) == '\'') {
                                    sb.append('\'');
                                    cur += 2;
                                } else {
                                    cur++;
                                    break;
                                }
                            } else {
                                sb.append(ch);
                                cur++;
                            }
                        }
                        fields.add(sb.toString());
                    } else {
                        int j = cur;
                        while (j < n && sql.charAt(j) != ',' && sql.charAt(j) != ')') j++;
                        String token = sql.substring(cur, j).trim();
                        fields.add("NULL".equalsIgnoreCase(token) ? null : token);
                        cur = j;
                    }

                    while (cur < n && Character.isWhitespace(sql.charAt(cur))) cur++;
                    if (cur < n && sql.charAt(cur) == ',') {
                        cur++;
                    } else if (cur < n && sql.charAt(cur) == ')') {
                        cur++;
                        break;
                    }
                }
                if (!fields.isEmpty()) {
                    result.add(fields);
                }
            }
            idx = cur;
        }
        return result;
    }
}
