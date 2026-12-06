package com.datn.pc_store.modules.mining.service;

import ca.pfv.spmf.algorithms.clustering.distanceFunctions.DistanceEuclidian;
import ca.pfv.spmf.algorithms.clustering.kmeans.AlgoKMeans;
import ca.pfv.spmf.patterns.cluster.ClusterWithMean;
import ca.pfv.spmf.patterns.cluster.DoubleArray;
import ca.pfv.spmf.patterns.cluster.DoubleArrayInstance;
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
 * Pipeline 4: Phân cụm khách hàng theo mô hình RFM (Recency, Frequency, Monetary)
 * sử dụng Z-Score Normalization + SPMF AlgoKMeans + Silhouette Score.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerClusteringService {

    private static final String ALGORITHM_NAME = "SPMF AlgoKMeans (RFM + Z-Score + Silhouette)";
    private static final List<String> DEFAULT_4_LABELS = List.of(
            "VIP Giá trị cao",
            "Khách hàng Trung thành",
            "Khách hàng Tiềm năng",
            "Khách hàng Cần kích hoạt"
    );

    private final MiningRepository miningRepository;
    private final MiningProperties miningProperties;
    private final ObjectMapper objectMapper;

    public Long execute(
            MiningDataOrigin dataOrigin,
            int k,
            boolean activateOnSuccess,
            Long triggeredBy
    ) {
        long startNs = System.nanoTime();
        Map<String, Object> params = Map.of("k", k, "dataOrigin", dataOrigin.name());

        Long runId = miningRepository.insertRun(
                MiningModelType.RFM_CLUSTERING,
                ALGORITHM_NAME,
                dataOrigin,
                toJson(params),
                triggeredBy
        );

        try {
            boolean includeDemo = dataOrigin == MiningDataOrigin.DEMO_BENCHMARK;
            List<MiningRepository.CustomerRfmRow> customers = miningRepository.loadCustomerRfmRows(
                    includeDemo, miningProperties.getDemoSeedMaxOrderId()
            );

            int minRequired = includeDemo ? Math.max(k, 4) : Math.max(k, miningProperties.getMinRealCustomers());
            if (customers.size() < minRequired) {
                miningRepository.finishRun(
                        runId,
                        MiningRunStatus.SKIPPED_INSUFFICIENT_DATA,
                        0,
                        toJson(Map.of("customerCount", customers.size(), "requiredMinCustomers", minRequired)),
                        String.format("Chưa đủ khách hàng có đơn hoàn tất (%d/%d khách ở chế độ %s).",
                                customers.size(), minRequired, dataOrigin.name())
                );
                return runId;
            }

            List<double[]> rawVectors = new ArrayList<>(customers.size());
            Map<Long, MiningRepository.CustomerRfmRow> customerById = new HashMap<>();
            for (MiningRepository.CustomerRfmRow c : customers) {
                customerById.put(c.userId(), c);
                // Đảo dấu Recency (-days) và lấy log10(Monetary) để 3 trục cùng chiều "càng lớn càng tốt"
                rawVectors.add(new double[]{
                        -c.recencyDays(),
                        c.frequency(),
                        Math.log10(Math.max(1.0, c.monetary()))
                });
            }

            ZScoreNormalizer.NormalizationResult norm = ZScoreNormalizer.normalize(rawVectors);
            List<String> spmfLines = new ArrayList<>(customers.size() * 2 + 3);
            spmfLines.add("@ATTRIBUTEDEF=negRecency");
            spmfLines.add("@ATTRIBUTEDEF=frequency");
            spmfLines.add("@ATTRIBUTEDEF=logMonetary");
            for (int i = 0; i < customers.size(); i++) {
                double[] v = norm.normalizedVectors().get(i);
                spmfLines.add("@NAME=" + customers.get(i).userId());
                spmfLines.add(String.format(Locale.US, "%.6f %.6f %.6f", v[0], v[1], v[2]));
            }

            List<ClusterWithMean> rawClusters;
            try (SpmfTempFileScope tempScope = new SpmfTempFileScope()) {
                Path inputFile = tempScope.writeLines("spmf-rfm-kmeans-", spmfLines);
                AlgoKMeans kMeans = new AlgoKMeans();
                rawClusters = kMeans.runAlgorithm(inputFile.toString(), k, new DistanceEuclidian(), " ");
            }

            // Sắp xếp cụm giảm dần theo Monetary trung bình để cụm 0 luôn là VIP
            List<ClusterWithMean> nonEmpty = rawClusters.stream()
                    .filter(c -> c.getVectors() != null && !c.getVectors().isEmpty())
                    .sorted(Comparator.comparingDouble((ClusterWithMean c) -> avgClusterMonetary(c, customerById)).reversed())
                    .toList();

            List<double[]> orderedVectors = new ArrayList<>();
            List<Integer> orderedClusterIds = new ArrayList<>();
            List<Long> orderedUserIds = new ArrayList<>();
            Map<Integer, String> labelByClusterId = new HashMap<>();

            for (int cIdx = 0; cIdx < nonEmpty.size(); cIdx++) {
                labelByClusterId.put(cIdx, resolveLabel(cIdx, nonEmpty.size()));
                for (DoubleArray da : nonEmpty.get(cIdx).getVectors()) {
                    if (da instanceof DoubleArrayInstance inst) {
                        orderedUserIds.add(Long.parseLong(inst.getName().trim()));
                        orderedVectors.add(da.data);
                        orderedClusterIds.add(cIdx);
                    }
                }
            }

            SilhouetteScorer.SilhouetteResult sil = SilhouetteScorer.compute(orderedVectors, orderedClusterIds);

            List<MiningRepository.CustomerClusterInsertRow> insertRows = new ArrayList<>(orderedUserIds.size());
            for (int i = 0; i < orderedUserIds.size(); i++) {
                Long uid = orderedUserIds.get(i);
                int cid = orderedClusterIds.get(i);
                MiningRepository.CustomerRfmRow row = customerById.get(uid);
                insertRows.add(new MiningRepository.CustomerClusterInsertRow(
                        uid,
                        cid,
                        labelByClusterId.get(cid),
                        row.recencyDays(),
                        row.frequency(),
                        row.monetary(),
                        sil.sampleScores()[i]
                ));
            }

            miningRepository.batchInsertCustomerClusters(runId, insertRows);

            long runtimeMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
            Map<String, Object> metrics = new LinkedHashMap<>();
            metrics.put("customerCount", insertRows.size());
            metrics.put("clusterCount", nonEmpty.size());
            metrics.put("globalSilhouetteScore", sil.globalScore());
            metrics.put("runtimeMs", runtimeMs);

            miningRepository.finishRun(
                    runId,
                    MiningRunStatus.SUCCESS,
                    insertRows.size(),
                    toJson(metrics),
                    String.format("Phân cụm thành công %d khách hàng thành %d phân khúc (%s)",
                            insertRows.size(), nonEmpty.size(), dataOrigin.name())
            );

            if (activateOnSuccess) {
                miningRepository.activateRun(runId, MiningModelType.RFM_CLUSTERING);
            }
            return runId;
        } catch (Exception e) {
            log.error("Lỗi khi chạy CustomerClusteringService (runId={}): {}", runId, e.getMessage(), e);
            miningRepository.finishRun(runId, MiningRunStatus.FAILED, 0, toJson(Map.of("error", e.getMessage())),
                    "Thất bại: " + truncate(e.getMessage(), 450));
            return runId;
        }
    }

    private double avgClusterMonetary(ClusterWithMean cluster, Map<Long, MiningRepository.CustomerRfmRow> map) {
        double sum = 0.0;
        int cnt = 0;
        for (DoubleArray da : cluster.getVectors()) {
            if (da instanceof DoubleArrayInstance inst) {
                MiningRepository.CustomerRfmRow row = map.get(Long.parseLong(inst.getName().trim()));
                if (row != null) {
                    sum += row.monetary();
                    cnt++;
                }
            }
        }
        return cnt > 0 ? sum / cnt : 0.0;
    }

    private String resolveLabel(int idx, int total) {
        if (total == 4 && idx < DEFAULT_4_LABELS.size()) {
            return DEFAULT_4_LABELS.get(idx);
        }
        if (total == 3) {
            return List.of("VIP Giá trị cao", "Khách hàng Trung thành", "Khách hàng Cần kích hoạt").get(idx);
        }
        if (total == 2) {
            return idx == 0 ? "Khách hàng Giá trị cao" : "Khách hàng Phổ thông";
        }
        return "Nhóm Khách hàng #" + (idx + 1);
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
