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
        when(dataRepository.loadRealCompletedOrderBaskets(anyLong())).thenReturn(Map.of());
        when(dataRepository.countWarmUsers(anyBoolean(), anyLong())).thenReturn(0);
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
    @DisplayName("Khách vãng lai (userId = null) nhận kết quả COLD_START_TRENDING theo rating thật từ dataset")
    void guestUserGetsColdStartTrending() {
        List<RecommendedProductResponse> recs = recommendationService.getPersonalizedRecommendations(null, 5);

        assertThat(recs).hasSize(3);
        assertThat(recs).allMatch(r -> "COLD_START_TRENDING".equals(r.getStrategy()));
        assertThat(recs.get(0).getAverageRating()).isGreaterThan(4.0);
    }
}
