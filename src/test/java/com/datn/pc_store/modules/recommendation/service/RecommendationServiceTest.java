package com.datn.pc_store.modules.recommendation.service;

import com.datn.pc_store.common.exception.ResourceNotFoundException;
import com.datn.pc_store.modules.product.enums.ProductType;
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
        recommendationService = new RecommendationService(dataRepository, new ObjectMapper());
        List<ProductFeatureRecord> sampleProducts = List.of(
                new ProductFeatureRecord(
                        30001L, "Laptop ASUS ROG Gaming", "LAP-0001", "laptop-asus-rog",
                        35_000_000L, "https://img/1.jpg",
                        "{\"category_type\":\"LAPTOP\",\"segment\":\"gaming\",\"brand\":\"ASUS\"}",
                        ProductType.OTHER, 10005L, "ASUS", 30007L, "Laptop Gaming", 10008L,
                        Set.of(30007L, 10008L), 5, 4.8, 4, 8
                ),
                new ProductFeatureRecord(
                        30002L, "Laptop MSI Katana Gaming", "LAP-0002", "laptop-msi-katana",
                        32_000_000L, "https://img/2.jpg",
                        "{\"category_type\":\"LAPTOP\",\"segment\":\"gaming\",\"brand\":\"MSI\"}",
                        ProductType.OTHER, 10002L, "MSI", 30007L, "Laptop Gaming", 10008L,
                        Set.of(30007L, 10008L), 5, 4.6, 3, 5
                )
        );
        when(dataRepository.loadActiveProducts()).thenReturn(sampleProducts);
        when(dataRepository.loadCompletedOrderBaskets()).thenReturn(Map.of());
        when(dataRepository.countWarmUsers()).thenReturn(2);
    }

    @Test
    @DisplayName("Cache mô hình trong bộ nhớ chỉ build 1 lần giữa các lời gọi liên tiếp và rebuild khi refreshModel()")
    void cachingAndManualRefreshWorkProperly() {
        RecommendationModelInfoResponse status1 = recommendationService.getModelStatus();
        List<RecommendedProductResponse> similar = recommendationService.getSimilarProducts(30001L, 5);

        assertThat(status1.getIndexedProducts()).isEqualTo(2);
        assertThat(similar).hasSize(1);
        assertThat(similar.get(0).getId()).isEqualTo(30002L);
        verify(dataRepository, times(1)).loadActiveProducts();

        recommendationService.refreshModel();
        verify(dataRepository, times(2)).loadActiveProducts();
    }

    @Test
    @DisplayName("Ném ResourceNotFoundException khi yêu cầu gợi ý cho productId không tồn tại")
    void throwsNotFoundForMissingProduct() {
        assertThatThrownBy(() -> recommendationService.getSimilarProducts(999999L, 5))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Khách vãng lai (userId = null) không truy vấn profile và nhận kết quả COLD_START_TRENDING")
    void guestUserGetsColdStartTrending() {
        List<RecommendedProductResponse> recs = recommendationService.getPersonalizedRecommendations(null, 5);

        assertThat(recs).hasSize(2);
        assertThat(recs).allMatch(r -> "COLD_START_TRENDING".equals(r.getStrategy()));
    }
}
