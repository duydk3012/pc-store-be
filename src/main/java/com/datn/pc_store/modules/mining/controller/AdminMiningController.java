package com.datn.pc_store.modules.mining.controller;

import com.datn.pc_store.common.dto.PageResponse;
import com.datn.pc_store.common.util.SecurityUtils;
import com.datn.pc_store.modules.mining.dto.AssociationRuleResponse;
import com.datn.pc_store.modules.mining.dto.CustomerClusterSummaryResponse;
import com.datn.pc_store.modules.mining.dto.MiningRunRequest;
import com.datn.pc_store.modules.mining.dto.MiningRunResponse;
import com.datn.pc_store.modules.mining.dto.ProductClusterSummaryResponse;
import com.datn.pc_store.modules.mining.dto.SequentialPatternResponse;
import com.datn.pc_store.modules.mining.enums.MiningDataOrigin;
import com.datn.pc_store.modules.mining.enums.MiningModelType;
import com.datn.pc_store.modules.mining.service.MiningOrchestratorService;
import com.datn.pc_store.modules.systemlog.annotation.LogActivity;
import com.datn.pc_store.modules.systemlog.enums.SystemLogAction;
import com.datn.pc_store.modules.systemlog.enums.SystemLogModule;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/mining")
@RequiredArgsConstructor
@Tag(name = "Data Mining (SPMF Admin)", description = "Quản trị & thực thi 4 thuật toán khai phá dữ liệu SPMF: Product Clustering (Catalog thật), FP-Growth Association Rules, PrefixSpan Sequential Patterns và K-Means RFM Clustering")
public class AdminMiningController {

    private final MiningOrchestratorService miningOrchestratorService;

    @PostMapping("/run")
    @LogActivity(
            module = SystemLogModule.SYSTEM,
            action = SystemLogAction.CREATE,
            resourceType = "MINING_MODEL_RUN",
            description = "Thực thi thuật toán khai phá dữ liệu SPMF"
    )
    @Operation(
            summary = "Thực thi thuật toán khai phá dữ liệu SPMF",
            description = "Chạy 1 trong 4 pipeline: PRODUCT_CLUSTERING (100% catalog thật), ASSOCIATION_RULE (FP-Growth), SEQUENTIAL_PATTERN (PrefixSpan), RFM_CLUSTERING (K-Means). Hỗ trợ tách biệt dataOrigin = REAL vs DEMO_BENCHMARK."
    )
    public ResponseEntity<MiningRunResponse> runMining(@Valid @RequestBody MiningRunRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(miningOrchestratorService.runMining(request, userId));
    }

    @GetMapping("/runs")
    @Operation(summary = "Xem lịch sử các phiên chạy khai phá dữ liệu (Model Registry)")
    public ResponseEntity<List<MiningRunResponse>> listRuns(
            @Parameter(description = "Lọc theo loại mô hình") @RequestParam(required = false) MiningModelType modelType,
            @Parameter(description = "Lọc theo nguồn dữ liệu (REAL / DEMO_BENCHMARK)") @RequestParam(required = false) MiningDataOrigin dataOrigin,
            @Parameter(description = "Số bản ghi tối đa (mặc định 30)") @RequestParam(required = false) Integer limit
    ) {
        return ResponseEntity.ok(miningOrchestratorService.listRuns(modelType, dataOrigin, limit));
    }

    @PostMapping("/runs/{id}/activate")
    @LogActivity(
            module = SystemLogModule.SYSTEM,
            action = SystemLogAction.UPDATE,
            resourceType = "MINING_MODEL_RUN",
            description = "Kích hoạt phiên bản mô hình khai phá dữ liệu SPMF"
    )
    @Operation(
            summary = "Kích hoạt hoặc Rollback phiên bản mô hình khai phá (Zero-Downtime)",
            description = "Đặt run được chọn thành is_active = 1 cho modelType tương ứng và tự động làm mới cache của RecommendationService."
    )
    public ResponseEntity<MiningRunResponse> activateRun(@PathVariable Long id) {
        return ResponseEntity.ok(miningOrchestratorService.activateRun(id));
    }

    @GetMapping("/product-clusters")
    @Operation(
            summary = "Tra cứu kết quả phân cụm sản phẩm thật theo giá & cấu hình (SPMF AlgoKMeans)",
            description = "Trả về 4 phân khúc giá & cấu hình kỹ thuật kèm giá min/avg/max, Silhouette Score và sản phẩm đại diện."
    )
    public ResponseEntity<ProductClusterSummaryResponse> getProductClusters(
            @Parameter(description = "ID phiên chạy (bỏ trống để lấy phiên active hiện tại)") @RequestParam(required = false) Long runId
    ) {
        return ResponseEntity.ok(miningOrchestratorService.getProductClustersSummary(runId));
    }

    @GetMapping("/product-clusters/items")
    @Operation(
            summary = "Tra cứu danh sách sản phẩm đã phân cụm có phân trang & bộ lọc",
            description = "Hỗ trợ lọc theo runId, clusterId, categoryId và từ khóa tên/mã sản phẩm trên toàn bộ sản phẩm đã phân cụm."
    )
    public ResponseEntity<PageResponse<ProductClusterSummaryResponse.ProductClusterSample>> getProductClusterItems(
            @Parameter(description = "ID phiên chạy (bỏ trống để lấy phiên active hiện tại)") @RequestParam(required = false) Long runId,
            @Parameter(description = "ID cụm phân khúc (0..K-1)") @RequestParam(required = false) Integer clusterId,
            @Parameter(description = "ID danh mục sản phẩm") @RequestParam(required = false) Long categoryId,
            @Parameter(description = "Từ khóa tìm theo tên hoặc mã sản phẩm") @RequestParam(required = false) String keyword,
            @Parameter(description = "Chỉ số trang (bắt đầu từ 0, mặc định 0)") @RequestParam(required = false, defaultValue = "0") Integer page,
            @Parameter(description = "Kích thước trang (1..100, mặc định 20)") @RequestParam(required = false, defaultValue = "20") Integer size
    ) {
        return ResponseEntity.ok(
                miningOrchestratorService.getProductClusterItems(runId, clusterId, categoryId, keyword, page, size)
        );
    }

    @GetMapping("/association-rules")
    @Operation(summary = "Tra cứu danh sách luật kết hợp mua kèm (SPMF FP-Growth + Agrawal94)")
    public ResponseEntity<List<AssociationRuleResponse>> getAssociationRules(
            @Parameter(description = "ID phiên chạy (bỏ trống để lấy phiên active)") @RequestParam(required = false) Long runId,
            @Parameter(description = "Lọc hệ số Lift tối thiểu") @RequestParam(required = false) Double minLift,
            @Parameter(description = "Lọc độ tin cậy Confidence tối thiểu") @RequestParam(required = false) Double minConfidence,
            @Parameter(description = "Số luật tối đa (mặc định 50)") @RequestParam(required = false) Integer limit
    ) {
        return ResponseEntity.ok(miningOrchestratorService.getAssociationRules(runId, minLift, minConfidence, limit));
    }

    @GetMapping("/sequential-patterns")
    @Operation(summary = "Tra cứu chuỗi hành vi mua nối tiếp của khách hàng (SPMF PrefixSpan)")
    public ResponseEntity<List<SequentialPatternResponse>> getSequentialPatterns(
            @Parameter(description = "ID phiên chạy (bỏ trống để lấy phiên active)") @RequestParam(required = false) Long runId,
            @Parameter(description = "Số mẫu chuỗi tối đa (mặc định 50)") @RequestParam(required = false) Integer limit
    ) {
        return ResponseEntity.ok(miningOrchestratorService.getSequentialPatterns(runId, limit));
    }

    @GetMapping("/clusters/summary")
    @Operation(summary = "Thống kê phân cụm khách hàng RFM (SPMF AlgoKMeans + Silhouette Score)")
    public ResponseEntity<CustomerClusterSummaryResponse> getCustomerClustersSummary(
            @Parameter(description = "ID phiên chạy (bỏ trống để lấy phiên active)") @RequestParam(required = false) Long runId
    ) {
        return ResponseEntity.ok(miningOrchestratorService.getCustomerClustersSummary(runId));
    }
}
