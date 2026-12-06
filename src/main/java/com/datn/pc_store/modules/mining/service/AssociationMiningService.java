package com.datn.pc_store.modules.mining.service;

import ca.pfv.spmf.algorithms.associationrules.agrawal94_association_rules.AlgoAgrawalFaster94;
import ca.pfv.spmf.algorithms.associationrules.agrawal94_association_rules.AssocRule;
import ca.pfv.spmf.algorithms.associationrules.agrawal94_association_rules.AssocRules;
import ca.pfv.spmf.algorithms.frequentpatterns.fpgrowth.AlgoFPGrowth;
import ca.pfv.spmf.patterns.itemset_array_integers_with_count.Itemsets;
import com.datn.pc_store.modules.mining.adapter.SpmfIdMapper;
import com.datn.pc_store.modules.mining.adapter.SpmfTempFileScope;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Pipeline 2: Khai phá luật kết hợp giỏ hàng bằng SPMF AlgoFPGrowth (in-memory) + AlgoAgrawalFaster94.
 * Bảo vệ Production: ở chế độ REAL chỉ chạy khi số đơn hoàn tất thực tế >= minRealOrders.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AssociationMiningService {

    private static final String ALGORITHM_NAME = "SPMF AlgoFPGrowth + AlgoAgrawalFaster94";
    private static final int MAX_PERSISTED_RULES = 500;

    private final MiningRepository miningRepository;
    private final MiningProperties miningProperties;
    private final ObjectMapper objectMapper;

    public Long execute(
            MiningDataOrigin dataOrigin,
            double minSupport,
            double minConfidence,
            double minLift,
            boolean activateOnSuccess,
            Long triggeredBy
    ) {
        long startNs = System.nanoTime();
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("minSupport", minSupport);
        params.put("minConfidence", minConfidence);
        params.put("minLift", minLift);
        params.put("dataOrigin", dataOrigin.name());

        Long runId = miningRepository.insertRun(
                MiningModelType.ASSOCIATION_RULE,
                ALGORITHM_NAME,
                dataOrigin,
                toJson(params),
                triggeredBy
        );

        try {
            boolean includeDemo = dataOrigin == MiningDataOrigin.DEMO_BENCHMARK;
            Map<Long, Set<Long>> allBaskets = miningRepository.loadCompletedOrderBaskets(
                    includeDemo, miningProperties.getDemoSeedMaxOrderId()
            );

            // Chỉ giữ các đơn hàng có ít nhất 2 sản phẩm khác nhau để khai phá mua kèm
            List<Set<Long>> multiItemBaskets = allBaskets.values().stream()
                    .filter(b -> b != null && b.size() >= 2)
                    .toList();

            int minRequired = includeDemo ? 5 : miningProperties.getMinRealOrders();
            if (multiItemBaskets.size() < minRequired) {
                Map<String, Object> skipMetrics = Map.of(
                        "totalCompletedOrders", allBaskets.size(),
                        "multiItemTransactions", multiItemBaskets.size(),
                        "requiredMinTransactions", minRequired
                );
                miningRepository.finishRun(
                        runId,
                        MiningRunStatus.SKIPPED_INSUFFICIENT_DATA,
                        0,
                        toJson(skipMetrics),
                        String.format("Chưa đủ dữ liệu giao dịch (%d/%d đơn >= 2 SP ở chế độ %s). Hệ thống tiếp tục dùng Content-Based + Hardware Compatibility.",
                                multiItemBaskets.size(), minRequired, dataOrigin.name())
                );
                return runId;
            }

            SpmfIdMapper mapper = new SpmfIdMapper();
            List<String> txLines = new ArrayList<>(multiItemBaskets.size());
            for (Set<Long> basket : multiItemBaskets) {
                List<Integer> sortedIds = mapper.mapAndSortAscending(basket);
                txLines.add(sortedIds.stream().map(String::valueOf).collect(Collectors.joining(" ")));
            }

            AssocRules spmfRules;
            int dbSize;
            try (SpmfTempFileScope tempScope = new SpmfTempFileScope()) {
                Path inputFile = tempScope.writeLines("spmf-fpgrowth-", txLines);

                AlgoFPGrowth fpGrowth = new AlgoFPGrowth();
                fpGrowth.setMaximumPatternLength(4);
                Itemsets frequentItemsets = fpGrowth.runAlgorithm(inputFile.toString(), null, minSupport);
                dbSize = fpGrowth.getDatabaseSize();

                AlgoAgrawalFaster94 agrawal = new AlgoAgrawalFaster94();
                agrawal.setMaxAntecedentLength(2);
                agrawal.setMaxConsequentLength(2);
                spmfRules = agrawal.runAlgorithm(frequentItemsets, null, dbSize, minConfidence, minLift);
            }

            List<AssocRule> filtered = new ArrayList<>();
            if (spmfRules != null && spmfRules.getRules() != null) {
                for (AssocRule r : spmfRules.getRules()) {
                    if (r.getLift() >= minLift && r.getConfidence() >= minConfidence) {
                        filtered.add(r);
                    }
                }
            }

            filtered.sort(Comparator.comparingDouble(AssocRule::getLift).reversed()
                    .thenComparingDouble(AssocRule::getConfidence).reversed()
                    .thenComparingInt(AssocRule::getAbsoluteSupport).reversed());

            List<AssocRule> topRules = filtered.size() > MAX_PERSISTED_RULES
                    ? filtered.subList(0, MAX_PERSISTED_RULES)
                    : filtered;

            List<MiningRepository.AssociationRuleInsertRow> insertRows = new ArrayList<>(topRules.size());
            double liftSum = 0.0;
            double confSum = 0.0;
            for (AssocRule r : topRules) {
                List<Long> antIds = mapper.reverseAll(r.getItemset1());
                List<Long> conIds = mapper.reverseAll(r.getItemset2());
                double support = round4(r.getRelativeSupport(dbSize));
                double conf = round4(r.getConfidence());
                double lift = round4(r.getLift());
                liftSum += lift;
                confSum += conf;
                insertRows.add(new MiningRepository.AssociationRuleInsertRow(
                        toJson(antIds),
                        toJson(conIds),
                        support,
                        conf,
                        lift,
                        r.getAbsoluteSupport()
                ));
            }

            miningRepository.batchInsertAssociationRules(runId, insertRows);

            long runtimeMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
            Map<String, Object> metrics = new LinkedHashMap<>();
            metrics.put("transactionCount", dbSize);
            metrics.put("distinctItems", mapper.size());
            metrics.put("ruleCount", insertRows.size());
            metrics.put("avgLift", insertRows.isEmpty() ? 0.0 : round4(liftSum / insertRows.size()));
            metrics.put("avgConfidence", insertRows.isEmpty() ? 0.0 : round4(confSum / insertRows.size()));
            metrics.put("runtimeMs", runtimeMs);

            miningRepository.finishRun(
                    runId,
                    MiningRunStatus.SUCCESS,
                    insertRows.size(),
                    toJson(metrics),
                    String.format("Khai phá thành công %d luật kết hợp từ %d giao dịch (%s)",
                            insertRows.size(), dbSize, dataOrigin.name())
            );

            if (activateOnSuccess && !insertRows.isEmpty()) {
                miningRepository.activateRun(runId, MiningModelType.ASSOCIATION_RULE);
            }
            return runId;
        } catch (Exception e) {
            log.error("Lỗi khi chạy AssociationMiningService (runId={}): {}", runId, e.getMessage(), e);
            miningRepository.finishRun(runId, MiningRunStatus.FAILED, 0, toJson(Map.of("error", e.getMessage())),
                    "Thất bại: " + truncate(e.getMessage(), 450));
            return runId;
        }
    }

    private double round4(double v) {
        return Math.round(v * 10000.0) / 10000.0;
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
