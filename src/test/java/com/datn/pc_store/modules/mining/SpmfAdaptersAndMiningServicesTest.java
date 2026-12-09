package com.datn.pc_store.modules.mining;

import com.datn.pc_store.common.dto.PageResponse;
import com.datn.pc_store.common.exception.BadRequestException;
import com.datn.pc_store.modules.mining.adapter.SilhouetteScorer;
import com.datn.pc_store.modules.mining.adapter.SpmfIdMapper;
import com.datn.pc_store.modules.mining.adapter.SpmfTempFileScope;
import com.datn.pc_store.modules.mining.adapter.ZScoreNormalizer;
import com.datn.pc_store.modules.mining.config.MiningProperties;
import com.datn.pc_store.modules.mining.dto.ProductClusterSummaryResponse;
import com.datn.pc_store.modules.mining.enums.MiningDataOrigin;
import com.datn.pc_store.modules.mining.enums.MiningModelType;
import com.datn.pc_store.modules.mining.enums.MiningRunStatus;
import com.datn.pc_store.modules.mining.enums.SequenceGranularity;
import com.datn.pc_store.modules.mining.repository.MiningRepository;
import com.datn.pc_store.modules.mining.service.AssociationMiningService;
import com.datn.pc_store.modules.mining.service.CustomerClusteringService;
import com.datn.pc_store.modules.mining.service.MiningOrchestratorService;
import com.datn.pc_store.modules.mining.service.ProductClusteringService;
import com.datn.pc_store.modules.mining.service.SequentialMiningService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SpmfAdaptersAndMiningServicesTest {

    @Mock
    private MiningRepository miningRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("SpmfIdMapper ánh xạ 2 chiều chính xác kể cả BIGINT vượt Integer.MAX_VALUE")
    void spmfIdMapperHandlesBigIntSafely() {
        SpmfIdMapper mapper = new SpmfIdMapper();
        long hugeId = (long) Integer.MAX_VALUE + 500_000L;
        int sid1 = mapper.toSpmfId(hugeId);
        int sid2 = mapper.toSpmfId(30001L);

        assertThat(sid1).isEqualTo(1);
        assertThat(sid2).isEqualTo(2);
        assertThat(mapper.toDbId(sid1)).isEqualTo(hugeId);
        assertThat(mapper.mapAndSortAscending(List.of(30001L, hugeId))).containsExactly(1, 2);
    }

    @Test
    @DisplayName("SpmfTempFileScope luôn xóa sạch file tạm kể cả khi xảy ra ngoại lệ")
    void tempFileScopeCleansUpOnException() {
        final Path[] created = new Path[1];
        assertThatThrownBy(() -> {
            try (SpmfTempFileScope scope = new SpmfTempFileScope()) {
                created[0] = scope.writeLines("spmf-test-", List.of("1 2 3"));
                assertThat(Files.exists(created[0])).isTrue();
                throw new IllegalStateException("Simulated failure");
            }
        }).isInstanceOf(IllegalStateException.class);

        assertThat(Files.exists(created[0])).isFalse();
    }

    @Test
    @DisplayName("ZScoreNormalizer xử lý an toàn cột có độ lệch chuẩn bằng 0 (không NaN) & SilhouetteScorer chính xác")
    void zScoreAndSilhouetteComputeCleanly() {
        List<double[]> raw = List.of(
                new double[]{1.0, 5.0},
                new double[]{1.1, 5.0},
                new double[]{10.0, 5.0},
                new double[]{10.1, 5.0}
        );
        ZScoreNormalizer.NormalizationResult norm = ZScoreNormalizer.normalize(raw);
        for (double[] v : norm.normalizedVectors()) {
            assertThat(v[1]).isEqualTo(0.0); // std = 0 -> 0.0, không NaN
            assertThat(Double.isNaN(v[0])).isFalse();
        }

        SilhouetteScorer.SilhouetteResult sil = SilhouetteScorer.compute(norm.normalizedVectors(), List.of(0, 0, 1, 1));
        assertThat(sil.globalScore()).isGreaterThan(0.9);
    }

    @Test
    @DisplayName("AssociationMiningService ghi SKIPPED_INSUFFICIENT_DATA khi chế độ REAL chưa đạt ngưỡng minRealOrders")
    void associationMiningSkipsWhenRealOrdersBelowThreshold() {
        MiningProperties props = new MiningProperties();
        props.setMinRealOrders(50);
        AssociationMiningService service = new AssociationMiningService(miningRepository, props, objectMapper);

        when(miningRepository.insertRun(eq(MiningModelType.ASSOCIATION_RULE), anyString(), eq(MiningDataOrigin.REAL), anyString(), any()))
                .thenReturn(101L);
        when(miningRepository.loadCompletedOrderBaskets(false, props.getDemoSeedMaxOrderId()))
                .thenReturn(Map.of(40001L, Set.of(30001L, 30002L)));

        Long runId = service.execute(MiningDataOrigin.REAL, 0.05, 0.30, 1.1, true, 10001L);

        assertThat(runId).isEqualTo(101L);
        verify(miningRepository).finishRun(eq(101L), eq(MiningRunStatus.SKIPPED_INSUFFICIENT_DATA), eq(0), anyString(), anyString());
    }

    @Test
    @DisplayName("AssociationMiningService chạy thật SPMF AlgoFPGrowth + AlgoAgrawalFaster94 tìm đúng luật Support/Confidence/Lift")
    @SuppressWarnings("unchecked")
    void associationMiningRunsRealSpmfFPGrowthAndAgrawal() {
        MiningProperties props = new MiningProperties();
        AssociationMiningService service = new AssociationMiningService(miningRepository, props, objectMapper);

        Map<Long, Set<Long>> baskets = new LinkedHashMap<>();
        for (long i = 1; i <= 6; i++) {
            baskets.put(i, Set.of(30081L, 30113L, 30144L)); // AM5 combo
        }
        for (long i = 7; i <= 10; i++) {
            baskets.put(i, Set.of(30001L, 30335L)); // Laptop + Mouse combo
        }

        when(miningRepository.insertRun(eq(MiningModelType.ASSOCIATION_RULE), anyString(), eq(MiningDataOrigin.DEMO_BENCHMARK), anyString(), any()))
                .thenReturn(102L);
        when(miningRepository.loadCompletedOrderBaskets(true, props.getDemoSeedMaxOrderId())).thenReturn(baskets);

        Long runId = service.execute(MiningDataOrigin.DEMO_BENCHMARK, 0.20, 0.50, 1.1, true, 10001L);

        assertThat(runId).isEqualTo(102L);
        ArgumentCaptor<List<MiningRepository.AssociationRuleInsertRow>> captor = ArgumentCaptor.forClass(List.class);
        verify(miningRepository).batchInsertAssociationRules(eq(102L), captor.capture());
        assertThat(captor.getValue()).isNotEmpty();
        assertThat(captor.getValue()).allMatch(r -> r.lift() >= 1.1 && r.confidence() >= 0.50);
        verify(miningRepository).finishRun(eq(102L), eq(MiningRunStatus.SUCCESS), anyInt(), anyString(), anyString());
        verify(miningRepository).activateRun(102L, MiningModelType.ASSOCIATION_RULE);
    }

    @Test
    @DisplayName("ProductClusteringService chạy thật SPMF AlgoKMeans phân cụm Catalog thật (cả JSON lẫn NguyenCongPC Key:Value)")
    @SuppressWarnings("unchecked")
    void productClusteringRunsRealSpmfKMeans() {
        MiningProperties props = new MiningProperties();
        ProductClusteringService service = new ProductClusteringService(miningRepository, props, objectMapper);

        List<MiningRepository.CatalogProductRow> products = List.of(
                new MiningRepository.CatalogProductRow(101L, "Chuột phổ thông", "M1", 350_000L,
                        "Hãng sản xuất: Logitech; DPI: 800; Chuẩn kết nối: Có dây", 10024L, "Chuột máy tính"),
                new MiningRepository.CatalogProductRow(102L, "Bàn phím phổ thông", "K1", 450_000L,
                        "{\"rating_avg\":4.2}", 10023L, "Bàn phím"),
                new MiningRepository.CatalogProductRow(103L, "Laptop tầm trung", "L1", 18_000_000L,
                        "CPU: Intel Core i5 (10 nhân); RAM: 16GB DDR5; Ổ cứng: 512GB NVMe", 10003L, "Laptop Văn phòng"),
                new MiningRepository.CatalogProductRow(104L, "Laptop Gaming cao cấp", "L2", 45_000_000L,
                        "CPU: AMD Ryzen 9 (16 nhân); RAM: 32GB DDR5; VGA: NVIDIA GeForce RTX 4070 8GB", 10002L, "Laptop Gaming"),
                new MiningRepository.CatalogProductRow(105L, "GPU RTX 5090 Flagship", "G1", 65_000_000L,
                        "Nhà sản xuất chip (GPU Vendor): NVIDIA; Dung lượng VRAM: 32GB; Nguồn đề xuất (Recommended PSU): 1000W", 10012L, "VGA"),
                new MiningRepository.CatalogProductRow(106L, "CPU Ryzen 9 9950X", "C1", 17_000_000L,
                        "Socket: AM5; Tổng số nhân (Cores): 16 Nhân; Chuẩn RAM hỗ trợ: DDR5", 10009L, "CPU")
        );

        when(miningRepository.insertRun(eq(MiningModelType.PRODUCT_CLUSTERING), anyString(), eq(MiningDataOrigin.REAL), anyString(), any()))
                .thenReturn(201L);
        when(miningRepository.loadCatalogProductsForClustering(props.getMinClusterPriceVnd())).thenReturn(products);

        Long runId = service.execute(3, true, 10001L);

        assertThat(runId).isEqualTo(201L);
        ArgumentCaptor<List<MiningRepository.ProductClusterInsertRow>> captor = ArgumentCaptor.forClass(List.class);
        verify(miningRepository).batchInsertProductClusters(eq(201L), captor.capture());
        assertThat(captor.getValue()).hasSize(6);
        // Bảo đảm sản phẩm NguyenCongPC đọc được specScore > 35.0
        assertThat(captor.getValue()).anyMatch(r -> r.productId() == 105L && r.specScore() > 60.0);
        verify(miningRepository).finishRun(eq(201L), eq(MiningRunStatus.SUCCESS), eq(6), anyString(), anyString());
        verify(miningRepository).activateRun(201L, MiningModelType.PRODUCT_CLUSTERING);
    }

    @Test
    @DisplayName("SequentialMiningService chạy thật SPMF AlgoPrefixSpan tìm đúng chuỗi mua nối tiếp 2 bước")
    @SuppressWarnings("unchecked")
    void sequentialMiningRunsRealSpmfPrefixSpan() {
        MiningProperties props = new MiningProperties();
        SequentialMiningService service = new SequentialMiningService(miningRepository, props, objectMapper);

        Map<Long, List<Set<Long>>> seqs = Map.of(
                10011L, List.of(Set.of(30007L), Set.of(30005L, 30006L)),
                10012L, List.of(Set.of(30007L), Set.of(30005L)),
                10013L, List.of(Set.of(30007L), Set.of(30005L, 30004L)),
                10014L, List.of(Set.of(10002L, 10003L), Set.of(30002L, 30003L))
        );

        when(miningRepository.insertRun(eq(MiningModelType.SEQUENTIAL_PATTERN), anyString(), eq(MiningDataOrigin.DEMO_BENCHMARK), anyString(), any()))
                .thenReturn(301L);
        when(miningRepository.loadCustomerOrderSequences(true, props.getDemoSeedMaxOrderId(), SequenceGranularity.CATEGORY))
                .thenReturn(seqs);

        Long runId = service.execute(MiningDataOrigin.DEMO_BENCHMARK, 0.50, SequenceGranularity.CATEGORY, true, 10001L);

        assertThat(runId).isEqualTo(301L);
        ArgumentCaptor<List<MiningRepository.SequentialPatternInsertRow>> captor = ArgumentCaptor.forClass(List.class);
        verify(miningRepository).batchInsertSequentialPatterns(eq(301L), captor.capture());
        assertThat(captor.getValue()).isNotEmpty();
        verify(miningRepository).finishRun(eq(301L), eq(MiningRunStatus.SUCCESS), anyInt(), anyString(), anyString());
    }

    @Test
    @DisplayName("CustomerClusteringService xử lý biên khi số khách < ngưỡng yêu cầu -> SKIPPED_INSUFFICIENT_DATA")
    void customerClusteringSkipsWhenInsufficientCustomers() {
        MiningProperties props = new MiningProperties();
        props.setMinRealCustomers(20);
        CustomerClusteringService service = new CustomerClusteringService(miningRepository, props, objectMapper);

        when(miningRepository.insertRun(eq(MiningModelType.RFM_CLUSTERING), anyString(), eq(MiningDataOrigin.REAL), anyString(), any()))
                .thenReturn(401L);
        when(miningRepository.loadCustomerRfmRows(false, props.getDemoSeedMaxOrderId()))
                .thenReturn(List.of(new MiningRepository.CustomerRfmRow(10011L, "u1", "User 1", 2, 1, 5_000_000L)));

        Long runId = service.execute(MiningDataOrigin.REAL, 4, true, 10001L);

        assertThat(runId).isEqualTo(401L);
        verify(miningRepository).finishRun(eq(401L), eq(MiningRunStatus.SKIPPED_INSUFFICIENT_DATA), eq(0), anyString(), anyString());
    }

    @Test
    @DisplayName("MiningOrchestratorService.getProductClusterItems hỗ trợ phân trang, lọc và xử lý runId không hợp lệ")
    void getProductClusterItemsReturnsPagedResponse() {
        ProductClusteringService productSvc = org.mockito.Mockito.mock(ProductClusteringService.class);
        AssociationMiningService assocSvc = org.mockito.Mockito.mock(AssociationMiningService.class);
        SequentialMiningService seqSvc = org.mockito.Mockito.mock(SequentialMiningService.class);
        CustomerClusteringService rfmSvc = org.mockito.Mockito.mock(CustomerClusteringService.class);
        ApplicationEventPublisher publisher = org.mockito.Mockito.mock(ApplicationEventPublisher.class);
        MiningOrchestratorService orchestrator = new MiningOrchestratorService(
                miningRepository, productSvc, assocSvc, seqSvc, rfmSvc, publisher, objectMapper
        );

        // 1. Chưa có phiên active -> trả PageResponse rỗng
        when(miningRepository.findActiveRun(MiningModelType.PRODUCT_CLUSTERING)).thenReturn(Optional.empty());
        PageResponse<ProductClusterSummaryResponse.ProductClusterSample> emptyPage =
                orchestrator.getProductClusterItems(null, null, null, null, 0, 20);
        assertThat(emptyPage.isEmpty()).isTrue();
        assertThat(emptyPage.getTotalElements()).isZero();

        // 2. Có phiên active -> phân trang & map clusterId, clusterLabel
        MiningRepository.MiningRunRecord activeRun = new MiningRepository.MiningRunRecord(
                10L, MiningModelType.PRODUCT_CLUSTERING, "SPMF AlgoKMeans", MiningDataOrigin.REAL,
                "{}", "{}", 25, MiningRunStatus.SUCCESS, true, "OK",
                Instant.now(), Instant.now(), 10001L
        );
        when(miningRepository.findActiveRun(MiningModelType.PRODUCT_CLUSTERING)).thenReturn(Optional.of(activeRun));
        when(miningRepository.countProductClusterItems(10L, 1, 10009L, "ryzen")).thenReturn(25L);
        when(miningRepository.findProductClusterItemsPaged(10L, 1, 10009L, "ryzen", 20, 0))
                .thenReturn(List.of(new MiningRepository.ProductClusterItemDetailRow(
                        260L, "CPU AMD Ryzen 5 5600GT", "NC-26176", "CPU - Bộ vi xử lý",
                        1, "Phân khúc Tầm trung", 3_690_000L, 58.0, 0.4812
                )));

        PageResponse<ProductClusterSummaryResponse.ProductClusterSample> paged =
                orchestrator.getProductClusterItems(null, 1, 10009L, "ryzen", 0, 20);
        assertThat(paged.isEmpty()).isFalse();
        assertThat(paged.getTotalElements()).isEqualTo(25L);
        assertThat(paged.getTotalPages()).isEqualTo(2);
        assertThat(paged.isFirst()).isTrue();
        assertThat(paged.isLast()).isFalse();
        assertThat(paged.getContent()).hasSize(1);
        assertThat(paged.getContent().get(0).getClusterId()).isEqualTo(1);
        assertThat(paged.getContent().get(0).getClusterLabel()).isEqualTo("Phân khúc Tầm trung");
        assertThat(paged.getContent().get(0).getProductCode()).isEqualTo("NC-26176");

        // 3. runId sai modelType -> ném BadRequestException
        MiningRepository.MiningRunRecord wrongRun = new MiningRepository.MiningRunRecord(
                99L, MiningModelType.ASSOCIATION_RULE, "FP-Growth", MiningDataOrigin.DEMO_BENCHMARK,
                "{}", "{}", 10, MiningRunStatus.SUCCESS, false, "OK",
                Instant.now(), Instant.now(), 10001L
        );
        when(miningRepository.findRunById(99L)).thenReturn(Optional.of(wrongRun));
        assertThatThrownBy(() -> orchestrator.getProductClusterItems(99L, null, null, null, 0, 20))
                .isInstanceOf(BadRequestException.class);
    }
}
