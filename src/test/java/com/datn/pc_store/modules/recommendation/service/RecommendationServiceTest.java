package com.datn.pc_store.modules.recommendation.service;

import com.datn.pc_store.common.exception.ResourceNotFoundException;
import com.datn.pc_store.modules.mining.config.MiningProperties;
import com.datn.pc_store.modules.mining.enums.MiningModelType;
import com.datn.pc_store.modules.mining.event.MiningModelActivatedEvent;
import com.datn.pc_store.modules.product.enums.ProductType;
import com.datn.pc_store.modules.recommendation.config.RecommendationProperties;
import com.datn.pc_store.modules.recommendation.dto.RecommendationModelInfoResponse;
import com.datn.pc_store.modules.recommendation.dto.RecommendedProductResponse;
import com.datn.pc_store.modules.recommendation.engine.ProductFeatureRecord;
import com.datn.pc_store.modules.recommendation.repository.RecommendationDataRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceTest {

    @Mock
    private RecommendationDataRepository dataRepository;

    private RecommendationService recommendationService;

    @BeforeEach
    void setUp() {
        RecommendationProperties rcmProps = new RecommendationProperties();
        MiningProperties miningProps = new MiningProperties();
        recommendationService = new RecommendationService(dataRepository, rcmProps, miningProps, new ObjectMapper());

        List<ProductFeatureRecord> sampleProducts = List.of(
                new ProductFeatureRecord(
                        30001L, "Laptop ASUS ROG Gaming", "LAP-0001", "laptop-asus-rog",
                        35_000_000L, "https://img/1.jpg",
                        "{\"category_type\":\"LAPTOP\",\"segment\":\"gaming\",\"brand\":\"ASUS\",\"rating_avg\":4.8}",
                        ProductType.OTHER, 10005L, "ASUS", 30007L, "Laptop Gaming", 10008L,
                        Set.of(30007L, 10008L), 5, 0.0, 0, 0
                ),
                new ProductFeatureRecord(
                        30002L, "Laptop MSI Katana Gaming", "LAP-0002", "laptop-msi-katana",
                        32_000_000L, "https://img/2.jpg",
                        "{\"category_type\":\"LAPTOP\",\"segment\":\"gaming\",\"brand\":\"MSI\",\"rating_avg\":4.6}",
                        ProductType.OTHER, 10002L, "MSI", 30007L, "Laptop Gaming", 10008L,
                        Set.of(30007L, 10008L), 5, 0.0, 0, 0
                ),
                new ProductFeatureRecord(
                        30060L, "Chuột Logitech G Pro X Superlight", "MOU-0001", "chuot-logitech-g-pro",
                        2_900_000L, "https://img/60.jpg",
                        "{\"category_type\":\"MOUSE\",\"brand\":\"Logitech\",\"connection_type\":\"Wireless\",\"rating_avg\":4.9}",
                        ProductType.OTHER, 10007L, "Logitech", 30005L, "Chuột máy tính", 10007L,
                        Set.of(30005L, 10007L), 5, 0.0, 0, 0
                )
        );
        when(dataRepository.loadActiveProducts(anyBoolean(), anyLong(), anyLong())).thenReturn(sampleProducts);
        when(dataRepository.loadActiveProductClusters()).thenReturn(Map.of(30001L, "Phân khúc Cao cấp", 30002L, "Phân khúc Cao cấp"));
        when(dataRepository.loadActiveAssociationRules(anyBoolean()))
                .thenReturn(new RecommendationDataRepository.ActiveMiningRulesSnapshot(List.of(), "NONE", 0));
        lenient().when(dataRepository.loadRealCompletedOrderBaskets(anyLong())).thenReturn(Map.of());
        lenient().when(dataRepository.countWarmUsers(anyBoolean(), anyLong(), anyLong())).thenReturn(0);
    }

    @Test
    @DisplayName("Cache mô hình trong bộ nhớ build 1 lần và tự động vô hiệu hóa khi nhận MiningModelActivatedEvent")
    void cachingAndMiningEventInvalidationWorkProperly() {
        RecommendationModelInfoResponse status1 = recommendationService.getModelStatus();
        List<RecommendedProductResponse> similar = recommendationService.getSimilarProducts(30001L, 5);

        assertThat(status1.getIndexedProducts()).isEqualTo(3);
        assertThat(status1.getActiveProductClusters()).isEqualTo(2);
        assertThat(status1.getAdaptiveMiningAlpha()).isEqualTo(0.0);
        assertThat(similar).hasSize(1);
        assertThat(similar.get(0).getId()).isEqualTo(30002L);
        verify(dataRepository, times(1)).loadActiveProducts(anyBoolean(), anyLong(), anyLong());

        // Kích hoạt sự kiện SPMF Product Clustering mới -> cache bị xóa -> lần gọi tiếp theo rebuild
        recommendationService.onMiningModelActivated(new MiningModelActivatedEvent(10L, MiningModelType.PRODUCT_CLUSTERING));
        recommendationService.getModelStatus();
        verify(dataRepository, times(2)).loadActiveProducts(anyBoolean(), anyLong(), anyLong());
    }

    @Test
    @DisplayName("Gợi ý theo giỏ hàng hiện tại (for-cart) trả về phụ kiện mua kèm phù hợp mà không cần lịch sử đơn hàng")
    void cartRecommendationsSuggestCompatibleCompanion() {
        when(dataRepository.loadActiveCartProductIds(10011L)).thenReturn(List.of(30001L));

        List<RecommendedProductResponse> recs = recommendationService.getCartRecommendations(10011L, 4);

        assertThat(recs).hasSize(1);
        assertThat(recs.get(0).getId()).isEqualTo(30060L);
        assertThat(recs.get(0).getStrategy()).isEqualTo("CART_COMPANION_COMPATIBLE");
    }

    @Test
    @DisplayName("Ném ResourceNotFoundException khi yêu cầu gợi ý cho productId không tồn tại")
    void throwsNotFoundForMissingProduct() {
        assertThatThrownBy(() -> recommendationService.getSimilarProducts(999999L, 5))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Khách vãng lai (userId = null) không có recentIds nhận COLD_START_TRENDING theo rating thật từ dataset")
    void guestUserGetsColdStartTrending() {
        List<RecommendedProductResponse> recs = recommendationService.getPersonalizedRecommendations(null, 5);

        assertThat(recs).hasSize(3);
        assertThat(recs).allMatch(r -> "COLD_START_TRENDING".equals(r.getStrategy()));
        assertThat(recs.get(0).getAverageRating()).isGreaterThan(4.0);
    }

    @Test
    @DisplayName("Khách vãng lai có recentIds nhận PERSONALIZED_HYBRID, ưu tiên tương đồng cấu hình và loại chính recentIds")
    void guestUserWithRecentIdsGetsPersonalizedHybrid() {
        List<RecommendedProductResponse> recs = recommendationService.getPersonalizedRecommendations(null, List.of(30001L), 5);

        assertThat(recs).isNotEmpty();
        assertThat(recs).allMatch(r -> "PERSONALIZED_HYBRID".equals(r.getStrategy()));
        assertThat(recs.get(0).getId()).isEqualTo(30002L);
        assertThat(recs).extracting(RecommendedProductResponse::getId).doesNotContain(30001L);
    }

    @Test
    @DisplayName("for-items kiểm tra đồng thời tương thích phần cứng cho toàn bộ linh kiện đã chọn và fallback khi rỗng")
    void forItemsChecksHardwareCompatibilityAcrossAllSelectedItems() {
        List<ProductFeatureRecord> hardwareCatalog = List.of(
                new ProductFeatureRecord(
                        260L, "CPU AMD Ryzen 7 9800X3D", "CPU-AM5", "cpu-am5",
                        12_000_000L, "https://img/cpu.jpg",
                        "Socket: AM5; Chuẩn RAM hỗ trợ: DDR5",
                        ProductType.OTHER, 10002L, "AMD", 10009L, "CPU - Bộ vi xử lý", 10028L,
                        Set.of(10009L, 10028L), 5, 4.9, 10, 0
                ),
                new ProductFeatureRecord(
                        345L, "Mainboard MSI B650M GAMING PLUS WIFI", "MB-AM5", "mb-am5",
                        4_200_000L, "https://img/mb-am5.jpg",
                        "Socket: AM5; Chuẩn RAM hỗ trợ: DDR5; Kích thước: mATX",
                        ProductType.OTHER, 10003L, "MSI", 10010L, "Mainboard - Bo mạch chủ", 10028L,
                        Set.of(10010L, 10028L), 5, 4.8, 10, 0
                ),
                new ProductFeatureRecord(
                        599L, "Mainboard Gigabyte B760M LGA1700", "MB-1700", "mb-1700",
                        3_390_000L, "https://img/mb-1700.jpg",
                        "Socket: LGA1700; Chuẩn RAM hỗ trợ: DDR5; Kích thước: mATX",
                        ProductType.OTHER, 10004L, "Gigabyte", 10010L, "Mainboard - Bo mạch chủ", 10028L,
                        Set.of(10010L, 10028L), 5, 4.7, 10, 0
                ),
                new ProductFeatureRecord(
                        628L, "RAM GSKILL DDR5 32GB", "RAM-DDR5", "ram-ddr5",
                        2_900_000L, "https://img/ram5.jpg",
                        "Chuẩn RAM (Memory Type): DDR5; Loại RAM (Form Factor): U-DIMM",
                        ProductType.OTHER, 10005L, "G.Skill", 10011L, "RAM - Bộ nhớ trong", 10028L,
                        Set.of(10011L, 10028L), 5, 4.8, 10, 0
                ),
                new ProductFeatureRecord(
                        629L, "RAM Corsair DDR4 16GB", "RAM-DDR4", "ram-ddr4",
                        990_000L, "https://img/ram4.jpg",
                        "Chuẩn RAM (Memory Type): DDR4; Loại RAM (Form Factor): U-DIMM",
                        ProductType.OTHER, 10006L, "Corsair", 10011L, "RAM - Bộ nhớ trong", 10028L,
                        Set.of(10011L, 10028L), 5, 4.6, 10, 0
                )
        );
        when(dataRepository.loadActiveProducts(anyBoolean(), anyLong(), anyLong())).thenReturn(hardwareCatalog);
        recommendationService.refreshModel();

        List<RecommendedProductResponse> compatible = recommendationService.getItemsRecommendations(List.of(260L, 345L), 6);
        assertThat(compatible).extracting(RecommendedProductResponse::getId).containsExactly(628L);
        assertThat(compatible).allMatch(r -> "CART_COMPANION_COMPATIBLE".equals(r.getStrategy()));

        List<RecommendedProductResponse> emptyFallback = recommendationService.getItemsRecommendations(List.of(), 4);
        assertThat(emptyFallback).isNotEmpty();
        assertThat(emptyFallback).allMatch(r -> "COLD_START_TRENDING".equals(r.getStrategy()));
    }

    @Test
    @DisplayName("rebuildModelSynchronized truyền đủ ranh giới đơn hàng và review thật vào countWarmUsers")
    void countWarmUsersIncludesRealReviewsAboveBoundary() {
        recommendationService.refreshModel();
        verify(dataRepository).countWarmUsers(true, 35002L, 30200L);
    }
}
