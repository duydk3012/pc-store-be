package com.datn.pc_store.modules.mining.service;

import ca.pfv.spmf.algorithms.clustering.distanceFunctions.DistanceEuclidian;
import ca.pfv.spmf.algorithms.clustering.kmeans.AlgoKMeans;
import ca.pfv.spmf.patterns.cluster.ClusterWithMean;
import ca.pfv.spmf.patterns.cluster.DoubleArray;
import ca.pfv.spmf.patterns.cluster.DoubleArrayInstance;
import com.datn.pc_store.common.util.HardwareSpecParser;
import com.datn.pc_store.modules.mining.adapter.SilhouetteScorer;
import com.datn.pc_store.modules.mining.adapter.SpmfTempFileScope;
import com.datn.pc_store.modules.mining.adapter.ZScoreNormalizer;
import com.datn.pc_store.modules.mining.config.MiningProperties;
import com.datn.pc_store.modules.mining.enums.MiningDataOrigin;
import com.datn.pc_store.modules.mining.enums.MiningModelType;
import com.datn.pc_store.modules.mining.enums.MiningRunStatus;
import com.datn.pc_store.modules.mining.repository.MiningRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pipeline 1: Phân cụm sản phẩm thật bằng SPMF AlgoKMeans + Z-Score + Silhouette Score.
 * Luôn chạy 100% trên dữ liệu Catalog thật (toàn bộ sản phẩm catalog thật đạt ngưỡng giá thương mại (>= minClusterPriceVnd), không phụ thuộc đơn hàng giả).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductClusteringService {

    private static final String ALGORITHM_NAME = "SPMF AlgoKMeans (Catalog Price & Spec Segmentation)";
    private static final List<String> DEFAULT_4_LABELS = List.of(
            "Phân khúc Phổ thông",
            "Phân khúc Tầm trung",
            "Phân khúc Cao cấp",
            "Phân khúc Flagship / Chuyên nghiệp"
    );

    private final MiningRepository miningRepository;
    private final MiningProperties miningProperties;
    private final ObjectMapper objectMapper;

    public Long execute(int k, boolean activateOnSuccess, Long triggeredBy) {
        long startNs = System.nanoTime();
        Map<String, Object> params = Map.of(
                "k", k,
                "minPriceVnd", miningProperties.getMinClusterPriceVnd(),
                "features", List.of("log10Price", "categoryPriceRatio", "specScore")
        );
        // Product Clustering luôn dựa 100% trên Catalog thật
        Long runId = miningRepository.insertRun(
                MiningModelType.PRODUCT_CLUSTERING,
                ALGORITHM_NAME,
                MiningDataOrigin.REAL,
                toJson(params),
                triggeredBy
        );

        try {
            List<MiningRepository.CatalogProductRow> products =
                    miningRepository.loadCatalogProductsForClustering(miningProperties.getMinClusterPriceVnd());
            if (products.size() < k) {
                miningRepository.finishRun(
                        runId,
                        MiningRunStatus.SKIPPED_INSUFFICIENT_DATA,
                        0,
                        toJson(Map.of("productCount", products.size(), "requiredMin", k)),
                        "Chưa đủ sản phẩm ACTIVE có giá bán để phân cụm K=" + k
                );
                return runId;
            }

            // Tính giá trung bình theo từng danh mục để chuẩn hóa phân khúc nội bộ từng loại linh kiện
            Map<Long, List<Long>> pricesByCat = new HashMap<>();
            for (MiningRepository.CatalogProductRow p : products) {
                Long catKey = p.categoryId() != null ? p.categoryId() : -1L;
                pricesByCat.computeIfAbsent(catKey, key -> new ArrayList<>()).add(p.price());
            }
            Map<Long, Double> avgPriceByCat = new HashMap<>();
            for (Map.Entry<Long, List<Long>> e : pricesByCat.entrySet()) {
                double avg = e.getValue().stream().mapToLong(Long::longValue).average().orElse(1.0);
                avgPriceByCat.put(e.getKey(), Math.max(1.0, avg));
            }

            List<double[]> rawVectors = new ArrayList<>(products.size());
            Map<Long, MiningRepository.CatalogProductRow> productById = new HashMap<>();
            Map<Long, Double> specScoreById = new HashMap<>();

            for (MiningRepository.CatalogProductRow p : products) {
                productById.put(p.id(), p);
                Long catKey = p.categoryId() != null ? p.categoryId() : -1L;
                double logPrice = Math.log10(Math.max(1.0, p.price()));
                double catPriceRatio = Math.min(4.0, Math.max(0.1, p.price() / avgPriceByCat.get(catKey)));
                double specScore = HardwareSpecParser.computeSpecScore(
                        HardwareSpecParser.parse(p.specificationJson(), p.name(), objectMapper)
                );
                specScoreById.put(p.id(), specScore);
                rawVectors.add(new double[]{logPrice, catPriceRatio, specScore});
            }

            ZScoreNormalizer.NormalizationResult norm = ZScoreNormalizer.normalize(rawVectors);
            List<String> spmfLines = new ArrayList<>(products.size() * 2 + 3);
            spmfLines.add("@ATTRIBUTEDEF=logPrice");
            spmfLines.add("@ATTRIBUTEDEF=categoryPriceRatio");
            spmfLines.add("@ATTRIBUTEDEF=specScore");
            for (int i = 0; i < products.size(); i++) {
                double[] v = norm.normalizedVectors().get(i);
                spmfLines.add("@NAME=" + products.get(i).id());
                spmfLines.add(String.format(Locale.US, "%.6f %.6f %.6f", v[0], v[1], v[2]));
            }

            List<ClusterWithMean> rawClusters;
            try (SpmfTempFileScope tempScope = new SpmfTempFileScope()) {
                Path inputFile = tempScope.writeLines("spmf-product-kmeans-", spmfLines);
                AlgoKMeans kMeans = new AlgoKMeans();
                rawClusters = kMeans.runAlgorithm(inputFile.toString(), k, new DistanceEuclidian(), " ");
            }

            // Lọc cụm không rỗng và sắp xếp tăng dần theo (avgPrice + avgCatPriceRatio) để gán nhãn nhất quán
            List<ClusterWithMean> nonEmpty = rawClusters.stream()
                    .filter(c -> c.getVectors() != null && !c.getVectors().isEmpty())
                    .sorted(Comparator.comparingDouble(c -> computeClusterTierIndex(c, productById, specScoreById)))
                    .toList();

            List<double[]> orderedVectors = new ArrayList<>();
            List<Integer> orderedClusterIds = new ArrayList<>();
            List<Long> orderedProductIds = new ArrayList<>();
            Map<Integer, String> labelByClusterId = new HashMap<>();

            for (int cIdx = 0; cIdx < nonEmpty.size(); cIdx++) {
                String label = resolveClusterLabel(cIdx, nonEmpty.size());
                labelByClusterId.put(cIdx, label);
                for (DoubleArray da : nonEmpty.get(cIdx).getVectors()) {
                    if (da instanceof DoubleArrayInstance inst) {
                        Long pid = Long.parseLong(inst.getName().trim());
                        orderedProductIds.add(pid);
                        orderedVectors.add(da.data);
                        orderedClusterIds.add(cIdx);
                    }
                }
            }

            SilhouetteScorer.SilhouetteResult sil = SilhouetteScorer.compute(orderedVectors, orderedClusterIds);

            List<MiningRepository.ProductClusterInsertRow> insertRows = new ArrayList<>(orderedProductIds.size());
            for (int i = 0; i < orderedProductIds.size(); i++) {
                Long pid = orderedProductIds.get(i);
                int cid = orderedClusterIds.get(i);
                MiningRepository.CatalogProductRow prod = productById.get(pid);
                insertRows.add(new MiningRepository.ProductClusterInsertRow(
                        pid,
                        cid,
                        labelByClusterId.get(cid),
                        prod.price(),
                        Math.round(specScoreById.getOrDefault(pid, 0.0) * 100.0) / 100.0,
                        sil.sampleScores()[i]
                ));
            }

            miningRepository.batchInsertProductClusters(runId, insertRows);

            long runtimeMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
            Map<String, Object> metrics = new LinkedHashMap<>();
            metrics.put("productCount", insertRows.size());
            metrics.put("clusterCount", nonEmpty.size());
            metrics.put("globalSilhouetteScore", sil.globalScore());
            metrics.put("runtimeMs", runtimeMs);

            miningRepository.finishRun(
                    runId,
                    MiningRunStatus.SUCCESS,
                    insertRows.size(),
                    toJson(metrics),
                    "Phân cụm thành công " + insertRows.size() + " sản phẩm thật thành " + nonEmpty.size() + " phân khúc"
            );

            if (activateOnSuccess) {
                miningRepository.activateRun(runId, MiningModelType.PRODUCT_CLUSTERING);
            }
            return runId;
        } catch (Exception e) {
            log.error("Lỗi khi chạy ProductClusteringService (runId={}): {}", runId, e.getMessage(), e);
            miningRepository.finishRun(runId, MiningRunStatus.FAILED, 0, toJson(Map.of("error", e.getMessage())),
                    "Thất bại: " + truncate(e.getMessage(), 450));
            return runId;
        }
    }

    private double computeClusterTierIndex(
            ClusterWithMean cluster,
            Map<Long, MiningRepository.CatalogProductRow> productById,
            Map<Long, Double> specScoreById
    ) {
        double sum = 0.0;
        int cnt = 0;
        for (DoubleArray da : cluster.getVectors()) {
            if (da instanceof DoubleArrayInstance inst) {
                long pid = Long.parseLong(inst.getName().trim());
                MiningRepository.CatalogProductRow p = productById.get(pid);
                if (p != null) {
                    double logPrice = Math.log10(Math.max(1.0, p.price()));
                    double specNorm = specScoreById.getOrDefault(pid, 40.0) / 100.0;
                    sum += logPrice + 0.5 * specNorm;
                    cnt++;
                }
            }
        }
        return cnt > 0 ? sum / cnt : 0.0;
    }

    private String resolveClusterLabel(int index, int total) {
        if (total == 4 && index < DEFAULT_4_LABELS.size()) {
            return DEFAULT_4_LABELS.get(index);
        }
        if (total == 3) {
            return List.of("Phân khúc Phổ thông", "Phân khúc Tầm trung", "Phân khúc Cao cấp").get(index);
        }
        if (total == 2) {
            return index == 0 ? "Phân khúc Phổ thông / Tầm trung" : "Phân khúc Cao cấp / Flagship";
        }
        return "Phân khúc Sản phẩm #" + (index + 1);
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "{}";
        }
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }
}
