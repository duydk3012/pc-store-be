package com.datn.pc_store.modules.mining.service;

import com.datn.pc_store.common.dto.PageResponse;
import com.datn.pc_store.common.exception.BadRequestException;
import com.datn.pc_store.common.exception.ResourceNotFoundException;
import com.datn.pc_store.modules.mining.dto.AssociationRuleResponse;
import com.datn.pc_store.modules.mining.dto.CustomerClusterSummaryResponse;
import com.datn.pc_store.modules.mining.dto.MiningRunRequest;
import com.datn.pc_store.modules.mining.dto.MiningRunResponse;
import com.datn.pc_store.modules.mining.dto.ProductClusterSummaryResponse;
import com.datn.pc_store.modules.mining.dto.SequentialPatternResponse;
import com.datn.pc_store.modules.mining.enums.MiningDataOrigin;
import com.datn.pc_store.modules.mining.enums.MiningModelType;
import com.datn.pc_store.modules.mining.enums.MiningRunStatus;
import com.datn.pc_store.modules.mining.enums.SequenceGranularity;
import com.datn.pc_store.modules.mining.event.MiningModelActivatedEvent;
import com.datn.pc_store.modules.mining.repository.MiningRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

/**
 * Điều phối trung tâm cho 4 pipeline khai phá dữ liệu SPMF, khóa đơn luồng (single-flight),
 * quản lý phiên bản active/rollback và phát sự kiện đồng bộ cho RecommendationService.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MiningOrchestratorService {

    private final MiningRepository miningRepository;
    private final ProductClusteringService productClusteringService;
    private final AssociationMiningService associationMiningService;
    private final SequentialMiningService sequentialMiningService;
    private final CustomerClusteringService customerClusteringService;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    private final AtomicBoolean runningLock = new AtomicBoolean(false);

    public MiningRunResponse runMining(MiningRunRequest request, Long triggeredBy) {
        validateRequest(request);

        if (!runningLock.compareAndSet(false, true)) {
            throw new BadRequestException("Hệ thống đang thực thi một phiên khai phá dữ liệu khác, vui lòng thử lại sau giây lát.");
        }

        try {
            MiningModelType type = request.getModelType();
            MiningDataOrigin origin = request.getDataOrigin() != null ? request.getDataOrigin() : MiningDataOrigin.REAL;
            boolean activate = request.getActivateOnSuccess() == null || request.getActivateOnSuccess();

            Long runId = switch (type) {
                case PRODUCT_CLUSTERING -> {
                    int k = request.getK() != null ? request.getK() : 4;
                    yield productClusteringService.execute(k, activate, triggeredBy);
                }
                case ASSOCIATION_RULE -> {
                    double minSup = request.getMinSupport() != null ? request.getMinSupport() : 0.025;
                    double minConf = request.getMinConfidence() != null ? request.getMinConfidence() : 0.30;
                    double minLift = request.getMinLift() != null ? request.getMinLift() : 1.2;
                    yield associationMiningService.execute(origin, minSup, minConf, minLift, activate, triggeredBy);
                }
                case SEQUENTIAL_PATTERN -> {
                    SequenceGranularity gran = request.getGranularity() != null
                            ? request.getGranularity()
                            : SequenceGranularity.CATEGORY;
                    double defaultSup = gran == SequenceGranularity.CATEGORY ? 0.15 : 0.08;
                    double minSup = request.getMinSupport() != null ? request.getMinSupport() : defaultSup;
                    yield sequentialMiningService.execute(origin, minSup, gran, activate, triggeredBy);
                }
                case RFM_CLUSTERING -> {
                    int k = request.getK() != null ? request.getK() : 4;
                    yield customerClusteringService.execute(origin, k, activate, triggeredBy);
                }
            };

            MiningRepository.MiningRunRecord record = miningRepository.findRunById(runId)
                    .orElseThrow(() -> new ResourceNotFoundException("Phiên chạy khai phá", "id", runId));

            if (record.active()) {
                eventPublisher.publishEvent(new MiningModelActivatedEvent(runId, type));
            }
            return toRunResponse(record);
        } finally {
            runningLock.set(false);
        }
    }

    @Transactional
    public MiningRunResponse activateRun(Long runId) {
        MiningRepository.MiningRunRecord record = miningRepository.findRunById(runId)
                .orElseThrow(() -> new ResourceNotFoundException("Phiên chạy khai phá", "id", runId));

        if (record.status() != MiningRunStatus.SUCCESS) {
            throw new BadRequestException("Chỉ có thể kích hoạt phiên chạy có trạng thái SUCCESS (hiện tại: " + record.status() + ").");
        }

        miningRepository.activateRun(runId, record.modelType());
        eventPublisher.publishEvent(new MiningModelActivatedEvent(runId, record.modelType()));

        MiningRepository.MiningRunRecord updated = miningRepository.findRunById(runId).orElse(record);
        return toRunResponse(updated);
    }

    @Transactional(readOnly = true)
    public List<MiningRunResponse> listRuns(MiningModelType modelType, MiningDataOrigin dataOrigin, Integer limit) {
        int safeLimit = (limit == null || limit <= 0) ? 30 : Math.min(limit, 100);
        return miningRepository.listRuns(modelType, dataOrigin, safeLimit).stream()
                .map(this::toRunResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductClusterSummaryResponse getProductClustersSummary(Long runId) {
        Optional<MiningRepository.MiningRunRecord> runOpt = resolveRun(runId, MiningModelType.PRODUCT_CLUSTERING);
        if (runOpt.isEmpty()) {
            return ProductClusterSummaryResponse.builder()
                    .totalProducts(0)
                    .globalSilhouetteScore(0.0)
                    .clusters(List.of())
                    .build();
        }
        MiningRepository.MiningRunRecord run = runOpt.get();
        List<MiningRepository.ProductClusterRow> rows = miningRepository.findProductClustersByRunId(run.id());
        Map<Long, MiningRepository.ProductBrief> briefMap = miningRepository.loadProductBriefMap();

        Map<Integer, List<MiningRepository.ProductClusterRow>> byCluster = new LinkedHashMap<>();
        for (MiningRepository.ProductClusterRow r : rows) {
            byCluster.computeIfAbsent(r.clusterId(), k -> new ArrayList<>()).add(r);
        }

        List<ProductClusterSummaryResponse.ProductClusterGroup> groups = new ArrayList<>();
        for (Map.Entry<Integer, List<MiningRepository.ProductClusterRow>> e : byCluster.entrySet()) {
            List<MiningRepository.ProductClusterRow> members = e.getValue();
            long minP = members.stream().mapToLong(MiningRepository.ProductClusterRow::priceVnd).min().orElse(0L);
            long maxP = members.stream().mapToLong(MiningRepository.ProductClusterRow::priceVnd).max().orElse(0L);
            long avgP = Math.round(members.stream().mapToLong(MiningRepository.ProductClusterRow::priceVnd).average().orElse(0.0));
            double avgSpec = round2(members.stream().mapToDouble(MiningRepository.ProductClusterRow::specScore).average().orElse(0.0));
            double avgSil = round4(members.stream().mapToDouble(MiningRepository.ProductClusterRow::silhouetteSample).average().orElse(0.0));

            List<ProductClusterSummaryResponse.ProductClusterSample> samples = members.stream()
                    .limit(8)
                    .map(m -> {
                        MiningRepository.ProductBrief b = briefMap.get(m.productId());
                        return ProductClusterSummaryResponse.ProductClusterSample.builder()
                                .productId(m.productId())
                                .productName(b != null ? b.name() : "SP #" + m.productId())
                                .productCode(b != null ? b.code() : "")
                                .categoryName(b != null ? b.categoryName() : "")
                                .clusterId(m.clusterId())
                                .clusterLabel(m.clusterLabel())
                                .priceVnd(m.priceVnd())
                                .specScore(m.specScore())
                                .silhouetteSample(m.silhouetteSample())
                                .build();
                    })
                    .toList();

            groups.add(ProductClusterSummaryResponse.ProductClusterGroup.builder()
                    .clusterId(e.getKey())
                    .clusterLabel(members.get(0).clusterLabel())
                    .productCount(members.size())
                    .minPriceVnd(minP)
                    .avgPriceVnd(avgP)
                    .maxPriceVnd(maxP)
                    .avgSpecScore(avgSpec)
                    .avgSilhouette(avgSil)
                    .sampleProducts(samples)
                    .build());
        }

        Map<String, Object> metrics = parseJsonMap(run.metricsJson());
        double globalSil = metrics.get("globalSilhouetteScore") instanceof Number n ? n.doubleValue() : 0.0;

        return ProductClusterSummaryResponse.builder()
                .runId(run.id())
                .dataOrigin(run.dataOrigin())
                .finishedAt(run.finishedAt())
                .totalProducts(rows.size())
                .globalSilhouetteScore(globalSil)
                .clusters(groups)
                .build();
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductClusterSummaryResponse.ProductClusterSample> getProductClusterItems(
            Long runId,
            Integer clusterId,
            Long categoryId,
            String keyword,
            Integer page,
            Integer size
    ) {
        int safePage = (page == null || page < 0) ? 0 : page;
        int safeSize = (size == null || size <= 0) ? 20 : Math.min(size, 100);

        Optional<MiningRepository.MiningRunRecord> runOpt = resolveRun(runId, MiningModelType.PRODUCT_CLUSTERING);
        if (runOpt.isEmpty()) {
            return PageResponse.<ProductClusterSummaryResponse.ProductClusterSample>builder()
                    .content(List.of())
                    .pageNumber(safePage)
                    .pageSize(safeSize)
                    .totalElements(0L)
                    .totalPages(0)
                    .first(safePage == 0)
                    .last(true)
                    .empty(true)
                    .build();
        }

        Long targetRunId = runOpt.get().id();
        long total = miningRepository.countProductClusterItems(targetRunId, clusterId, categoryId, keyword);
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / safeSize);
        long offsetLong = (long) safePage * safeSize;

        List<ProductClusterSummaryResponse.ProductClusterSample> content = List.of();
        if (total > 0 && offsetLong < total) {
            content = miningRepository.findProductClusterItemsPaged(
                            targetRunId, clusterId, categoryId, keyword, safeSize, (int) offsetLong
                    ).stream()
                    .map(row -> ProductClusterSummaryResponse.ProductClusterSample.builder()
                            .productId(row.productId())
                            .productName(row.productName())
                            .productCode(row.productCode())
                            .categoryName(row.categoryName())
                            .clusterId(row.clusterId())
                            .clusterLabel(row.clusterLabel())
                            .priceVnd(row.priceVnd())
                            .specScore(row.specScore())
                            .silhouetteSample(row.silhouetteSample())
                            .build())
                    .toList();
        }

        return PageResponse.<ProductClusterSummaryResponse.ProductClusterSample>builder()
                .content(content)
                .pageNumber(safePage)
                .pageSize(safeSize)
                .totalElements(total)
                .totalPages(totalPages)
                .first(safePage == 0)
                .last(totalPages == 0 || safePage >= totalPages - 1)
                .empty(content.isEmpty())
                .build();
    }

    @Transactional(readOnly = true)
    public List<AssociationRuleResponse> getAssociationRules(Long runId, Double minLift, Double minConfidence, Integer limit) {
        Optional<MiningRepository.MiningRunRecord> runOpt = resolveRun(runId, MiningModelType.ASSOCIATION_RULE);
        if (runOpt.isEmpty()) {
            return List.of();
        }
        int safeLimit = (limit == null || limit <= 0) ? 50 : Math.min(limit, 200);
        List<MiningRepository.AssociationRuleRow> rows = miningRepository.findAssociationRulesByRunId(
                runOpt.get().id(), minLift, minConfidence, safeLimit
        );
        Map<Long, MiningRepository.ProductBrief> briefMap = miningRepository.loadProductBriefMap();

        return rows.stream().map(r -> {
            List<Long> antIds = parseLongList(r.antecedentIdsJson());
            List<Long> conIds = parseLongList(r.consequentIdsJson());
            return AssociationRuleResponse.builder()
                    .id(r.id())
                    .runId(r.runId())
                    .antecedents(toItemRefs(antIds, briefMap))
                    .consequents(toItemRefs(conIds, briefMap))
                    .support(r.support())
                    .confidence(r.confidence())
                    .lift(r.lift())
                    .occurrenceCount(r.occurrenceCount())
                    .build();
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<SequentialPatternResponse> getSequentialPatterns(Long runId, Integer limit) {
        Optional<MiningRepository.MiningRunRecord> runOpt = resolveRun(runId, MiningModelType.SEQUENTIAL_PATTERN);
        if (runOpt.isEmpty()) {
            return List.of();
        }
        int safeLimit = (limit == null || limit <= 0) ? 50 : Math.min(limit, 200);
        List<MiningRepository.SequentialPatternRow> rows = miningRepository.findSequentialPatternsByRunId(
                runOpt.get().id(), safeLimit
        );
        Map<Long, String> catNames = miningRepository.loadCategoryNameMap();
        Map<Long, MiningRepository.ProductBrief> prodMap = miningRepository.loadProductBriefMap();

        return rows.stream().map(r -> {
            List<List<Long>> rawSteps = parseNestedLongList(r.sequenceJson());
            List<List<SequentialPatternResponse.StepItem>> steps = new ArrayList<>();
            List<String> stepLabels = new ArrayList<>();

            for (List<Long> stepIds : rawSteps) {
                List<SequentialPatternResponse.StepItem> items = new ArrayList<>();
                List<String> names = new ArrayList<>();
                for (Long id : stepIds) {
                    String name = r.granularity() == SequenceGranularity.CATEGORY
                            ? catNames.getOrDefault(id, "Danh mục #" + id)
                            : (prodMap.containsKey(id) ? prodMap.get(id).name() : "SP #" + id);
                    items.add(new SequentialPatternResponse.StepItem(id, name));
                    names.add(name);
                }
                steps.add(items);
                stepLabels.add("[" + String.join(" + ", names) + "]");
            }

            return SequentialPatternResponse.builder()
                    .id(r.id())
                    .runId(r.runId())
                    .granularity(r.granularity())
                    .steps(steps)
                    .readableJourney(String.join(" -> ", stepLabels))
                    .supportCount(r.supportCount())
                    .supportRatio(r.supportRatio())
                    .build();
        }).toList();
    }

    @Transactional(readOnly = true)
    public CustomerClusterSummaryResponse getCustomerClustersSummary(Long runId) {
        Optional<MiningRepository.MiningRunRecord> runOpt = resolveRun(runId, MiningModelType.RFM_CLUSTERING);
        if (runOpt.isEmpty()) {
            return CustomerClusterSummaryResponse.builder()
                    .totalCustomers(0)
                    .globalSilhouetteScore(0.0)
                    .clusters(List.of())
                    .build();
        }
        MiningRepository.MiningRunRecord run = runOpt.get();
        List<MiningRepository.CustomerClusterDetailRow> rows = miningRepository.findCustomerClustersByRunId(run.id());

        Map<Integer, List<MiningRepository.CustomerClusterDetailRow>> byCluster = new LinkedHashMap<>();
        for (MiningRepository.CustomerClusterDetailRow r : rows) {
            byCluster.computeIfAbsent(r.clusterId(), k -> new ArrayList<>()).add(r);
        }

        List<CustomerClusterSummaryResponse.CustomerClusterGroup> groups = new ArrayList<>();
        for (Map.Entry<Integer, List<MiningRepository.CustomerClusterDetailRow>> e : byCluster.entrySet()) {
            List<MiningRepository.CustomerClusterDetailRow> members = e.getValue();
            long totalRev = members.stream().mapToLong(MiningRepository.CustomerClusterDetailRow::monetary).sum();
            double avgRec = round2(members.stream().mapToInt(MiningRepository.CustomerClusterDetailRow::recencyDays).average().orElse(0.0));
            double avgFreq = round2(members.stream().mapToInt(MiningRepository.CustomerClusterDetailRow::frequency).average().orElse(0.0));
            long avgMon = Math.round(members.stream().mapToLong(MiningRepository.CustomerClusterDetailRow::monetary).average().orElse(0.0));
            double avgSil = round4(members.stream().mapToDouble(MiningRepository.CustomerClusterDetailRow::silhouetteSample).average().orElse(0.0));

            List<CustomerClusterSummaryResponse.CustomerClusterMember> dtoMembers = members.stream()
                    .sorted(Comparator.comparingLong(MiningRepository.CustomerClusterDetailRow::monetary).reversed())
                    .map(m -> CustomerClusterSummaryResponse.CustomerClusterMember.builder()
                            .userId(m.userId())
                            .username(m.username())
                            .fullName(m.fullName())
                            .recencyDays(m.recencyDays())
                            .frequency(m.frequency())
                            .monetaryVnd(m.monetary())
                            .silhouetteSample(m.silhouetteSample())
                            .build())
                    .toList();

            groups.add(CustomerClusterSummaryResponse.CustomerClusterGroup.builder()
                    .clusterId(e.getKey())
                    .clusterLabel(members.get(0).clusterLabel())
                    .customerCount(members.size())
                    .totalRevenueVnd(totalRev)
                    .avgRecencyDays(avgRec)
                    .avgFrequency(avgFreq)
                    .avgMonetaryVnd(avgMon)
                    .avgSilhouette(avgSil)
                    .members(dtoMembers)
                    .build());
        }

        Map<String, Object> metrics = parseJsonMap(run.metricsJson());
        double globalSil = metrics.get("globalSilhouetteScore") instanceof Number n ? n.doubleValue() : 0.0;

        return CustomerClusterSummaryResponse.builder()
                .runId(run.id())
                .dataOrigin(run.dataOrigin())
                .finishedAt(run.finishedAt())
                .totalCustomers(rows.size())
                .globalSilhouetteScore(globalSil)
                .clusters(groups)
                .build();
    }

    private Optional<MiningRepository.MiningRunRecord> resolveRun(Long runId, MiningModelType expectedType) {
        if (runId != null) {
            MiningRepository.MiningRunRecord r = miningRepository.findRunById(runId)
                    .orElseThrow(() -> new ResourceNotFoundException("Phiên chạy khai phá", "id", runId));
            if (r.modelType() != expectedType) {
                throw new BadRequestException("Phiên chạy #" + runId + " thuộc loại " + r.modelType() + ", không phải " + expectedType);
            }
            return Optional.of(r);
        }
        return miningRepository.findActiveRun(expectedType);
    }

    private void validateRequest(MiningRunRequest req) {
        if (req.getModelType() == null) {
            throw new BadRequestException("modelType không được để trống.");
        }
        if (req.getMinSupport() != null && (req.getMinSupport() <= 0.0 || req.getMinSupport() > 1.0)) {
            throw new BadRequestException("minSupport phải nằm trong khoảng (0, 1].");
        }
        if (req.getMinConfidence() != null && (req.getMinConfidence() <= 0.0 || req.getMinConfidence() > 1.0)) {
            throw new BadRequestException("minConfidence phải nằm trong khoảng (0, 1].");
        }
        if (req.getMinLift() != null && req.getMinLift() < 0.5) {
            throw new BadRequestException("minLift phải >= 0.5.");
        }
        if (req.getK() != null && (req.getK() < 2 || req.getK() > 10)) {
            throw new BadRequestException("Số cụm k phải nằm trong khoảng [2, 10].");
        }
    }

    private MiningRunResponse toRunResponse(MiningRepository.MiningRunRecord r) {
        return MiningRunResponse.builder()
                .id(r.id())
                .modelType(r.modelType())
                .algorithmName(r.algorithmName())
                .dataOrigin(r.dataOrigin())
                .parameters(parseJsonMap(r.parametersJson()))
                .metrics(parseJsonMap(r.metricsJson()))
                .recordCount(r.recordCount())
                .status(r.status())
                .active(r.active())
                .note(r.note())
                .startedAt(r.startedAt())
                .finishedAt(r.finishedAt())
                .createdBy(r.createdBy())
                .build();
    }

    private List<AssociationRuleResponse.ItemRef> toItemRefs(List<Long> ids, Map<Long, MiningRepository.ProductBrief> briefMap) {
        return ids.stream().map(id -> {
            MiningRepository.ProductBrief b = briefMap.get(id);
            return AssociationRuleResponse.ItemRef.builder()
                    .id(id)
                    .name(b != null ? b.name() : "SP #" + id)
                    .code(b != null ? b.code() : "")
                    .build();
        }).collect(Collectors.toList());
    }

    private Map<String, Object> parseJsonMap(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }

    private List<Long> parseLongList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private List<List<Long>> parseNestedLongList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private double round4(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }
}
