package com.datn.pc_store.modules.mining.service;

import ca.pfv.spmf.algorithms.sequentialpatterns.prefixspan.AlgoPrefixSpan;
import ca.pfv.spmf.algorithms.sequentialpatterns.prefixspan.SequentialPattern;
import ca.pfv.spmf.algorithms.sequentialpatterns.prefixspan.SequentialPatterns;
import ca.pfv.spmf.patterns.itemset_list_integers_without_support.Itemset;
import com.datn.pc_store.modules.mining.adapter.SpmfIdMapper;
import com.datn.pc_store.modules.mining.adapter.SpmfTempFileScope;
import com.datn.pc_store.modules.mining.config.MiningProperties;
import com.datn.pc_store.modules.mining.enums.MiningDataOrigin;
import com.datn.pc_store.modules.mining.enums.MiningModelType;
import com.datn.pc_store.modules.mining.enums.MiningRunStatus;
import com.datn.pc_store.modules.mining.enums.SequenceGranularity;
import com.datn.pc_store.modules.mining.repository.MiningRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Pipeline 3: Khai phá chuỗi hành trình mua nối tiếp của khách hàng bằng SPMF AlgoPrefixSpan.
 * Hỗ trợ mức Danh mục (CATEGORY - mặc định, trực quan cao) và mức Sản phẩm (PRODUCT).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SequentialMiningService {

    private static final String ALGORITHM_NAME = "SPMF AlgoPrefixSpan";
    private static final int MAX_PERSISTED_PATTERNS = 300;

    private final MiningRepository miningRepository;
    private final MiningProperties miningProperties;
    private final ObjectMapper objectMapper;

    public Long execute(
            MiningDataOrigin dataOrigin,
            double minSupport,
            SequenceGranularity granularity,
            boolean activateOnSuccess,
            Long triggeredBy
    ) {
        long startNs = System.nanoTime();
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("minSupport", minSupport);
        params.put("granularity", granularity.name());
        params.put("dataOrigin", dataOrigin.name());

        Long runId = miningRepository.insertRun(
                MiningModelType.SEQUENTIAL_PATTERN,
                ALGORITHM_NAME + " (" + granularity.name() + ")",
                dataOrigin,
                toJson(params),
                triggeredBy
        );

        try {
            boolean includeDemo = dataOrigin == MiningDataOrigin.DEMO_BENCHMARK;
            Map<Long, List<Set<Long>>> rawSeqs = miningRepository.loadCustomerOrderSequences(
                    includeDemo, miningProperties.getDemoSeedMaxOrderId(), granularity
            );

            // Giữ các khách hàng có ít nhất 2 đơn hàng nối tiếp
            List<List<Set<Long>>> multiStepSeqs = rawSeqs.values().stream()
                    .filter(s -> s != null && s.size() >= 2)
                    .toList();

            int minRequired = includeDemo ? 3 : miningProperties.getMinRealCustomers();
            if (multiStepSeqs.size() < minRequired) {
                miningRepository.finishRun(
                        runId,
                        MiningRunStatus.SKIPPED_INSUFFICIENT_DATA,
                        0,
                        toJson(Map.of(
                                "customerSequences", multiStepSeqs.size(),
                                "requiredMinSequences", minRequired
                        )),
                        String.format("Chưa đủ chuỗi khách hàng mua lặp lại (%d/%d khách ở chế độ %s).",
                                multiStepSeqs.size(), minRequired, dataOrigin.name())
                );
                return runId;
            }

            SpmfIdMapper mapper = new SpmfIdMapper();
            List<String> spmfLines = new ArrayList<>(multiStepSeqs.size());
            for (List<Set<Long>> seq : multiStepSeqs) {
                StringBuilder sb = new StringBuilder();
                for (Set<Long> itemset : seq) {
                    List<Integer> sorted = mapper.mapAndSortAscending(itemset);
                    if (sorted.isEmpty()) continue;
                    sb.append(sorted.stream().map(String::valueOf).collect(Collectors.joining(" ")))
                            .append(" -1 ");
                }
                if (!sb.isEmpty()) {
                    sb.append("-2");
                    spmfLines.add(sb.toString());
                }
            }

            SequentialPatterns patterns;
            try (SpmfTempFileScope tempScope = new SpmfTempFileScope()) {
                Path inputFile = tempScope.writeLines("spmf-prefixspan-", spmfLines);
                AlgoPrefixSpan prefixSpan = new AlgoPrefixSpan();
                prefixSpan.setMinimumPatternLength(2);
                prefixSpan.setMaximumPatternLength(4);
                patterns = prefixSpan.runAlgorithm(inputFile.toString(), minSupport, null);
            }

            int totalSeqs = Math.max(1, spmfLines.size());
            List<SequentialPattern> multiOrderPatterns = new ArrayList<>();
            if (patterns != null && patterns.getLevels() != null) {
                for (List<SequentialPattern> level : patterns.getLevels()) {
                    for (SequentialPattern sp : level) {
                        // Chỉ giữ chuỗi có từ 2 thời điểm (2 đơn hàng nối tiếp) trở lên: [A] -> [B]
                        if (sp.size() >= 2) {
                            multiOrderPatterns.add(sp);
                        }
                    }
                }
            }

            multiOrderPatterns.sort(Comparator.comparingInt(SequentialPattern::getAbsoluteSupport).reversed()
                    .thenComparingInt(SequentialPattern::size).reversed());

            List<SequentialPattern> topPatterns = multiOrderPatterns.size() > MAX_PERSISTED_PATTERNS
                    ? multiOrderPatterns.subList(0, MAX_PERSISTED_PATTERNS)
                    : multiOrderPatterns;

            List<MiningRepository.SequentialPatternInsertRow> insertRows = new ArrayList<>(topPatterns.size());
            for (SequentialPattern sp : topPatterns) {
                List<List<Long>> dbSteps = new ArrayList<>(sp.size());
                for (Itemset iset : sp.getItemsets()) {
                    dbSteps.add(mapper.reverseAll(iset.getItems()));
                }
                int supCnt = sp.getAbsoluteSupport();
                double supRatio = Math.round(((double) supCnt / totalSeqs) * 10000.0) / 10000.0;
                insertRows.add(new MiningRepository.SequentialPatternInsertRow(
                        granularity,
                        toJson(dbSteps),
                        supCnt,
                        supRatio
                ));
            }

            miningRepository.batchInsertSequentialPatterns(runId, insertRows);

            long runtimeMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
            Map<String, Object> metrics = new LinkedHashMap<>();
            metrics.put("sequenceCount", totalSeqs);
            metrics.put("patternCount", insertRows.size());
            metrics.put("granularity", granularity.name());
            metrics.put("runtimeMs", runtimeMs);

            miningRepository.finishRun(
                    runId,
                    MiningRunStatus.SUCCESS,
                    insertRows.size(),
                    toJson(metrics),
                    String.format("Khai phá thành công %d chuỗi mua nối tiếp (mức %s) từ %d khách hàng",
                            insertRows.size(), granularity.name(), totalSeqs)
            );

            if (activateOnSuccess && !insertRows.isEmpty()) {
                miningRepository.activateRun(runId, MiningModelType.SEQUENTIAL_PATTERN);
            }
            return runId;
        } catch (Exception e) {
            log.error("Lỗi khi chạy SequentialMiningService (runId={}): {}", runId, e.getMessage(), e);
            miningRepository.finishRun(runId, MiningRunStatus.FAILED, 0, toJson(Map.of("error", e.getMessage())),
                    "Thất bại: " + truncate(e.getMessage(), 450));
            return runId;
        }
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "[]";
        }
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }
}
