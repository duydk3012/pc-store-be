package com.datn.pc_store.modules.recommendation.controller;

import com.datn.pc_store.common.util.SecurityUtils;
import com.datn.pc_store.modules.recommendation.dto.RecommendationModelInfoResponse;
import com.datn.pc_store.modules.recommendation.dto.RecommendedProductResponse;
import com.datn.pc_store.modules.recommendation.service.RecommendationService;
import com.datn.pc_store.modules.systemlog.annotation.LogActivity;
import com.datn.pc_store.modules.systemlog.enums.SystemLogAction;
import com.datn.pc_store.modules.systemlog.enums.SystemLogModule;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "Recommendations", description = "Hệ thống gợi ý sản phẩm Hybrid (Content-Based TF-IDF + Co-Purchase + Hardware Compatibility)")
public class RecommendationController {

    private final RecommendationService recommendationService;

    @GetMapping("/api/recommendations/similar/{productId}")
    @SecurityRequirements
    @Operation(
            summary = "Gợi ý sản phẩm tương tự",
            description = "Dùng Content-Based TF-IDF trên thông số kỹ thuật JSON + độ gần phân khúc giá để tìm sản phẩm thay thế/tương đương còn tồn kho. Hoạt động tốt cho cả sản phẩm mới (Cold-Start)."
    )
    public ResponseEntity<List<RecommendedProductResponse>> getSimilarProducts(
            @Parameter(description = "ID sản phẩm đang xem", example = "30001") @PathVariable Long productId,
            @Parameter(description = "Số lượng sản phẩm tối đa (1..24, mặc định 8)") @RequestParam(required = false) Integer limit
    ) {
        return ResponseEntity.ok(recommendationService.getSimilarProducts(productId, limit));
    }

    @GetMapping("/api/recommendations/bought-together/{productId}")
    @SecurityRequirements
    @Operation(
            summary = "Gợi ý sản phẩm thường mua cùng & tương thích phần cứng",
            description = "Kết hợp ma trận đồng xuất hiện từ đơn hàng hoàn tất với luật tương thích phần cứng (Socket CPU–Mainboard, chuẩn RAM DDR4/DDR5, công suất nguồn PSU cho VGA) để gợi ý mua kèm."
    )
    public ResponseEntity<List<RecommendedProductResponse>> getBoughtTogether(
            @Parameter(description = "ID sản phẩm đang xem", example = "30081") @PathVariable Long productId,
            @Parameter(description = "Số lượng sản phẩm tối đa (1..24, mặc định 6)") @RequestParam(required = false) Integer limit
    ) {
        return ResponseEntity.ok(recommendationService.getBoughtTogetherProducts(productId, limit));
    }

    @GetMapping("/api/recommendations/for-cart")
    @Operation(
            summary = "Gợi ý linh kiện & phụ kiện tương thích cho giỏ hàng hiện tại",
            description = "Phân tích tất cả sản phẩm đang có trong giỏ hàng của khách đăng nhập, lọc cứng tương thích phần cứng (Socket, DDR, PSU) và đề xuất các danh mục còn thiếu để hoàn thiện bộ máy."
    )
    public ResponseEntity<List<RecommendedProductResponse>> getForCart(
            @Parameter(description = "Số lượng sản phẩm tối đa (1..24, mặc định 6)") @RequestParam(required = false) Integer limit
    ) {
        Long currentUserId = SecurityUtils.requireCurrentUser().getId();
        return ResponseEntity.ok(recommendationService.getCartRecommendations(currentUserId, limit));
    }

    @GetMapping("/api/recommendations/for-you")
    @Operation(
            summary = "Gợi ý cá nhân hóa cho người dùng",
            description = "Nếu đã đăng nhập (kèm JWT): tổng hợp vector sở thích từ lịch sử mua hàng, giỏ hàng, yêu thích và đánh giá >= 4 sao. Nếu là khách vãng lai hoặc tài khoản mới (Cold-Start): tự động chuyển sang gợi ý sản phẩm nổi bật."
    )
    public ResponseEntity<List<RecommendedProductResponse>> getForYou(
            @Parameter(description = "Số lượng sản phẩm tối đa (1..24, mặc định 12)") @RequestParam(required = false) Integer limit
    ) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(recommendationService.getPersonalizedRecommendations(currentUserId, limit));
    }

    @GetMapping("/api/recommendations/trending")
    @SecurityRequirements
    @Operation(
            summary = "Gợi ý sản phẩm nổi bật / xu hướng",
            description = "Xếp hạng theo điểm đánh giá trung bình Bayesian kết hợp số lượng đã bán; chỉ trả về sản phẩm còn hàng. Hỗ trợ lọc tùy chọn theo danh mục cha hoặc danh mục con."
    )
    public ResponseEntity<List<RecommendedProductResponse>> getTrending(
            @Parameter(description = "ID danh mục muốn lọc (tùy chọn)") @RequestParam(required = false) Long categoryId,
            @Parameter(description = "Số lượng sản phẩm tối đa (1..24, mặc định 12)") @RequestParam(required = false) Integer limit
    ) {
        return ResponseEntity.ok(recommendationService.getTrendingProducts(categoryId, limit));
    }

    @GetMapping("/api/admin/recommendations/status")
    @Operation(
            summary = "[Admin/Manager] Xem thông số trạng thái mô hình gợi ý",
            description = "Trả về số sản phẩm đã vector hóa, kích thước từ điển đặc trưng TF-IDF, số cặp mua kèm và thời điểm làm mới gần nhất."
    )
    public ResponseEntity<RecommendationModelInfoResponse> getModelStatus() {
        return ResponseEntity.ok(recommendationService.getModelStatus());
    }

    @PostMapping("/api/admin/recommendations/refresh")
    @LogActivity(
            module = SystemLogModule.SYSTEM,
            action = SystemLogAction.UPDATE,
            resourceType = "RECOMMENDATION_MODEL",
            description = "Làm mới chỉ mục mô hình gợi ý sản phẩm"
    )
    @Operation(
            summary = "[Admin/Manager] Làm mới chỉ mục mô hình gợi ý ngay lập tức",
            description = "Tải lại dữ liệu sản phẩm, tồn kho và đơn hàng từ MySQL để cập nhật ngay ma trận TF-IDF và Co-Purchase trong bộ nhớ."
    )
    public ResponseEntity<RecommendationModelInfoResponse> refreshModel() {
        return ResponseEntity.ok(recommendationService.refreshModel());
    }
}
