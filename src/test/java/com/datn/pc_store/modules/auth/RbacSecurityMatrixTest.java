package com.datn.pc_store.modules.auth;

import com.datn.pc_store.common.dto.PageResponse;
import com.datn.pc_store.common.exception.GlobalExceptionHandler;
import com.datn.pc_store.modules.analytics.controller.DashboardAnalyticsController;
import com.datn.pc_store.modules.analytics.controller.InventoryAnalyticsController;
import com.datn.pc_store.modules.analytics.controller.ProductAnalyticsController;
import com.datn.pc_store.modules.analytics.controller.RevenueAnalyticsController;
import com.datn.pc_store.modules.analytics.controller.TaxReportController;
import com.datn.pc_store.modules.analytics.dto.response.DashboardKpiResponse;
import com.datn.pc_store.modules.analytics.dto.response.InventorySummaryDto;
import com.datn.pc_store.modules.analytics.dto.response.TaxSummaryResponse;
import com.datn.pc_store.modules.analytics.service.DashboardAnalyticsService;
import com.datn.pc_store.modules.analytics.service.InventoryAnalyticsService;
import com.datn.pc_store.modules.analytics.service.ProductAnalyticsService;
import com.datn.pc_store.modules.analytics.service.RevenueAnalyticsService;
import com.datn.pc_store.modules.analytics.service.TaxCalculationService;
import com.datn.pc_store.modules.analytics.service.TaxExcelExportService;
import com.datn.pc_store.modules.auth.config.SecurityConfig;
import com.datn.pc_store.modules.auth.security.CustomUserDetails;
import com.datn.pc_store.modules.auth.security.CustomUserDetailsService;
import com.datn.pc_store.modules.auth.security.JwtAuthFilter;
import com.datn.pc_store.modules.auth.security.JwtService;
import com.datn.pc_store.modules.goodsreceipt.controller.ProductSerialController;
import com.datn.pc_store.modules.goodsreceipt.dto.ProductSerialResponse;
import com.datn.pc_store.modules.goodsreceipt.enums.ProductSerialStatus;
import com.datn.pc_store.modules.goodsreceipt.service.ProductSerialService;
import com.datn.pc_store.modules.systemlog.controller.SystemLogController;
import com.datn.pc_store.modules.systemlog.service.SystemLogService;
import com.datn.pc_store.modules.user.entity.User;
import com.datn.pc_store.modules.user.enums.RoleType;
import com.datn.pc_store.modules.user.enums.UserStatus;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Kiểm thử tích hợp SecurityFilterChain + JwtAuthFilter + @EnableMethodSecurity (@PreAuthorize)
 * cho ma trận phân quyền BE theo đúng vai trò FE (ADMIN, MANAGER, STAFF_WAREHOUSE, STAFF_SALES, STAFF_TECH, CUSTOMER).
 */
class RbacSecurityMatrixTest {

    private static final String JWT_SECRET = "0123456789abcdef0123456789abcdef0123456789abcdef";

    private AnnotationConfigWebApplicationContext wac;
    private MockMvc mockMvc;
    private Map<RoleType, String> tokensByRole;

    @BeforeEach
    void setUp() {
        wac = new AnnotationConfigWebApplicationContext();
        wac.setServletContext(new MockServletContext());
        TestPropertyValues.of("app.cors.allowed-origins=http://localhost:5173").applyTo(wac);
        wac.register(TestSecurityWebConfig.class);
        wac.refresh();

        Filter springSecurityFilterChain = wac.getBean("springSecurityFilterChain", Filter.class);
        mockMvc = MockMvcBuilders.webAppContextSetup(wac)
                .addFilters(springSecurityFilterChain)
                .build();

        JwtService jwtService = wac.getBean(JwtService.class);
        CustomUserDetailsService userDetailsService = wac.getBean(CustomUserDetailsService.class);

        tokensByRole = new EnumMap<>(RoleType.class);
        long idSeq = 100L;
        for (RoleType role : RoleType.values()) {
            String username = "user_" + role.name().toLowerCase();
            User u = User.builder()
                    .id(idSeq++)
                    .username(username)
                    .fullName(role.getLabel())
                    .role(role)
                    .status(UserStatus.ACTIVE)
                    .tokenVersion(1)
                    .build();
            when(userDetailsService.loadUserByUsername(username)).thenReturn(new CustomUserDetails(u));
            tokensByRole.put(role, jwtService.generateToken(u));
        }
    }

    @AfterEach
    void tearDown() {
        if (wac != null) {
            wac.close();
        }
    }

    private void expectStatus(RoleType role, HttpMethod method, String uri, HttpStatus expected) throws Exception {
        MockHttpServletRequestBuilder builder = request(method, uri);
        if (role != null) {
            builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokensByRole.get(role));
        }
        mockMvc.perform(builder)
                .andExpect(status().is(expected.value()));
    }

    @Test
    @DisplayName("Master data Admin GET mở cho 5 vai trò nội bộ; ghi vẫn khóa chặt cho ADMIN")
    void masterDataReadAndWriteMatrix() throws Exception {
        List<String> readPaths = List.of(
                "/api/admin/products",
                "/api/admin/products/1",
                "/api/admin/categories",
                "/api/admin/brands",
                "/api/admin/suppliers"
        );
        List<RoleType> internalRoles = List.of(
                RoleType.ADMIN, RoleType.MANAGER, RoleType.STAFF_WAREHOUSE, RoleType.STAFF_SALES, RoleType.STAFF_TECH
        );

        for (String path : readPaths) {
            expectStatus(null, HttpMethod.GET, path, HttpStatus.UNAUTHORIZED);
            expectStatus(RoleType.CUSTOMER, HttpMethod.GET, path, HttpStatus.FORBIDDEN);
            for (RoleType role : internalRoles) {
                expectStatus(role, HttpMethod.GET, path, HttpStatus.OK);
            }
        }

        List<String> writePaths = List.of(
                "/api/admin/products",
                "/api/admin/categories",
                "/api/admin/brands",
                "/api/admin/suppliers"
        );
        for (String path : writePaths) {
            expectStatus(RoleType.ADMIN, HttpMethod.POST, path, HttpStatus.CREATED);
            expectStatus(RoleType.MANAGER, HttpMethod.POST, path, HttpStatus.FORBIDDEN);
            expectStatus(RoleType.STAFF_WAREHOUSE, HttpMethod.POST, path, HttpStatus.FORBIDDEN);
            expectStatus(RoleType.STAFF_SALES, HttpMethod.POST, path, HttpStatus.FORBIDDEN);
            expectStatus(RoleType.STAFF_TECH, HttpMethod.POST, path, HttpStatus.FORBIDDEN);
            expectStatus(RoleType.CUSTOMER, HttpMethod.POST, path, HttpStatus.FORBIDDEN);
        }
    }

    @Test
    @DisplayName("Quản lý người dùng: GET mở cho ADMIN/MANAGER/SALES/TECH; POST mở cho ADMIN/SALES; PUT/PATCH/DELETE chỉ ADMIN")
    void userManagementMatrix() throws Exception {
        for (RoleType okReader : List.of(RoleType.ADMIN, RoleType.MANAGER, RoleType.STAFF_SALES, RoleType.STAFF_TECH)) {
            expectStatus(okReader, HttpMethod.GET, "/api/admin/users", HttpStatus.OK);
            expectStatus(okReader, HttpMethod.GET, "/api/admin/users/1", HttpStatus.OK);
        }
        expectStatus(RoleType.STAFF_WAREHOUSE, HttpMethod.GET, "/api/admin/users", HttpStatus.FORBIDDEN);
        expectStatus(RoleType.CUSTOMER, HttpMethod.GET, "/api/admin/users", HttpStatus.FORBIDDEN);

        expectStatus(RoleType.ADMIN, HttpMethod.POST, "/api/admin/users", HttpStatus.CREATED);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.POST, "/api/admin/users", HttpStatus.CREATED);
        expectStatus(RoleType.MANAGER, HttpMethod.POST, "/api/admin/users", HttpStatus.FORBIDDEN);
        expectStatus(RoleType.STAFF_WAREHOUSE, HttpMethod.POST, "/api/admin/users", HttpStatus.FORBIDDEN);
        expectStatus(RoleType.STAFF_TECH, HttpMethod.POST, "/api/admin/users", HttpStatus.FORBIDDEN);
        expectStatus(RoleType.CUSTOMER, HttpMethod.POST, "/api/admin/users", HttpStatus.FORBIDDEN);

        expectStatus(RoleType.ADMIN, HttpMethod.PUT, "/api/admin/users/1", HttpStatus.OK);
        expectStatus(RoleType.ADMIN, HttpMethod.PATCH, "/api/admin/users/1/status", HttpStatus.OK);
        expectStatus(RoleType.ADMIN, HttpMethod.DELETE, "/api/admin/users/1", HttpStatus.NO_CONTENT);

        for (RoleType nonAdmin : List.of(RoleType.MANAGER, RoleType.STAFF_SALES, RoleType.STAFF_TECH, RoleType.STAFF_WAREHOUSE)) {
            expectStatus(nonAdmin, HttpMethod.PUT, "/api/admin/users/1", HttpStatus.FORBIDDEN);
            expectStatus(nonAdmin, HttpMethod.PATCH, "/api/admin/users/1/status", HttpStatus.FORBIDDEN);
            expectStatus(nonAdmin, HttpMethod.DELETE, "/api/admin/users/1", HttpStatus.FORBIDDEN);
        }
    }

    @Test
    @DisplayName("Bảo hành & Linh kiện thay thế: phân tách rõ KHO, BÁN HÀNG, KỸ THUẬT, QUẢN LÝ, ADMIN")
    void warrantyAndSparePartsMatrix() throws Exception {
        // STAFF_WAREHOUSE: linh kiện thay thế & gán serial linh kiện bảo hành
        expectStatus(RoleType.STAFF_WAREHOUSE, HttpMethod.GET, "/api/admin/warranty-parts", HttpStatus.OK);
        expectStatus(RoleType.STAFF_WAREHOUSE, HttpMethod.PATCH, "/api/admin/warranty-parts/1/status", HttpStatus.OK);
        expectStatus(RoleType.STAFF_WAREHOUSE, HttpMethod.PUT, "/api/admin/warranty-requests/1/parts/2/assign-serials", HttpStatus.OK);
        expectStatus(RoleType.STAFF_WAREHOUSE, HttpMethod.DELETE, "/api/admin/warranty-requests/1/parts/2/serials/3", HttpStatus.OK);
        expectStatus(RoleType.STAFF_WAREHOUSE, HttpMethod.PUT, "/api/admin/warranty-requests/1/technical", HttpStatus.FORBIDDEN);
        expectStatus(RoleType.STAFF_WAREHOUSE, HttpMethod.POST, "/api/admin/warranty-requests/1/exchange", HttpStatus.FORBIDDEN);
        expectStatus(RoleType.STAFF_WAREHOUSE, HttpMethod.POST, "/api/admin/warranties/1/extend", HttpStatus.FORBIDDEN);

        // STAFF_SALES: tra cứu bảo hành & tiếp nhận phiếu lỗi; được đổi 1:1 tại quầy; không gia hạn/hủy hiệu lực, không xử lý kỹ thuật, không sửa chính sách
        expectStatus(RoleType.STAFF_SALES, HttpMethod.GET, "/api/admin/warranties", HttpStatus.OK);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.POST, "/api/admin/warranty-requests", HttpStatus.CREATED);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.POST, "/api/admin/warranty-requests/1/exchange", HttpStatus.OK);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.GET, "/api/warranties?orderId=1", HttpStatus.OK);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.POST, "/api/admin/warranties/1/extend", HttpStatus.FORBIDDEN);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.PATCH, "/api/admin/warranties/1/void", HttpStatus.FORBIDDEN);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.PATCH, "/api/admin/warranty-parts/1/status", HttpStatus.FORBIDDEN);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.PUT, "/api/admin/warranty-requests/1/technical", HttpStatus.FORBIDDEN);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.POST, "/api/admin/warranty-policies", HttpStatus.FORBIDDEN);

        // STAFF_TECH: kích hoạt/gia hạn/vô hiệu hóa, xử lý kỹ thuật, thêm linh kiện & tra cứu bảo hành
        expectStatus(RoleType.STAFF_TECH, HttpMethod.POST, "/api/admin/warranties/1/extend", HttpStatus.OK);
        expectStatus(RoleType.STAFF_TECH, HttpMethod.PATCH, "/api/admin/warranties/1/void", HttpStatus.OK);
        expectStatus(RoleType.STAFF_TECH, HttpMethod.PUT, "/api/admin/warranty-requests/1/technical", HttpStatus.OK);
        expectStatus(RoleType.STAFF_TECH, HttpMethod.POST, "/api/admin/warranty-requests/1/exchange", HttpStatus.OK);
        expectStatus(RoleType.STAFF_TECH, HttpMethod.POST, "/api/admin/warranty-requests/1/parts", HttpStatus.OK);
        expectStatus(RoleType.STAFF_TECH, HttpMethod.GET, "/api/warranties?orderId=1", HttpStatus.OK);
        expectStatus(RoleType.STAFF_TECH, HttpMethod.DELETE, "/api/admin/warranty-policies/1", HttpStatus.FORBIDDEN);

        // Chính sách bảo hành: chỉ ADMIN được ghi/xóa
        expectStatus(RoleType.ADMIN, HttpMethod.POST, "/api/admin/warranty-policies", HttpStatus.CREATED);
        expectStatus(RoleType.MANAGER, HttpMethod.POST, "/api/admin/warranty-policies", HttpStatus.FORBIDDEN);

        // Public lookup & Customer personal warranties
        expectStatus(null, HttpMethod.GET, "/api/warranties/lookup/SN-123", HttpStatus.OK);
        expectStatus(RoleType.CUSTOMER, HttpMethod.GET, "/api/warranties/my", HttpStatus.OK);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.GET, "/api/warranties/my", HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("Vận đơn, Serial kho, Đơn nhập & Đơn bán: khớp vai trò Kho, Bán hàng và Quản lý")
    void deliveryWarehouseAndOrderMatrix() throws Exception {
        // STAFF_SALES: xem vận đơn & cập nhật trạng thái vận đơn, nhưng không lập vận đơn / sửa metadata ĐVVC
        expectStatus(RoleType.STAFF_SALES, HttpMethod.GET, "/api/deliveries", HttpStatus.OK);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.GET, "/api/deliveries/by-resource/ORDER/10", HttpStatus.OK);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.PATCH, "/api/deliveries/1/status", HttpStatus.OK);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.POST, "/api/deliveries", HttpStatus.FORBIDDEN);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.PATCH, "/api/deliveries/1", HttpStatus.FORBIDDEN);

        // STAFF_WAREHOUSE: lập vận đơn, sửa metadata, bàn giao ĐVVC, gán serial, cập nhật serial; không xóa đơn hàng hay sửa PO
        expectStatus(RoleType.STAFF_WAREHOUSE, HttpMethod.POST, "/api/deliveries", HttpStatus.CREATED);
        expectStatus(RoleType.STAFF_WAREHOUSE, HttpMethod.PATCH, "/api/deliveries/1", HttpStatus.OK);
        expectStatus(RoleType.STAFF_WAREHOUSE, HttpMethod.POST, "/api/orders/1/assign-serials", HttpStatus.OK);
        expectStatus(RoleType.STAFF_WAREHOUSE, HttpMethod.POST, "/api/orders/1/handover", HttpStatus.OK);
        expectStatus(RoleType.STAFF_WAREHOUSE, HttpMethod.PATCH, "/api/product-serials/1/status?status=IN_STOCK", HttpStatus.OK);
        expectStatus(RoleType.STAFF_WAREHOUSE, HttpMethod.DELETE, "/api/orders/1", HttpStatus.FORBIDDEN);
        expectStatus(RoleType.STAFF_WAREHOUSE, HttpMethod.POST, "/api/purchase-orders", HttpStatus.FORBIDDEN);

        // STAFF_TECH & STAFF_SALES bị chặn sửa trạng thái product-serials thủ công bởi @PreAuthorize ở ProductSerialController
        expectStatus(RoleType.STAFF_TECH, HttpMethod.PATCH, "/api/product-serials/1/status?status=IN_STOCK", HttpStatus.FORBIDDEN);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.PATCH, "/api/product-serials/1/status?status=IN_STOCK", HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("Analytics, Tax Invoices, Mining & System Logs: kiểm tra @PreAuthorize cùng URL matchers")
    void analyticsAndSystemLogsMatrix() throws Exception {
        // STAFF_SALES xem được /api/analytics/tax/invoices và /api/analytics/products/**, nhưng bị chặn ở tax summary/excel & dashboard
        expectStatus(RoleType.STAFF_SALES, HttpMethod.GET, "/api/analytics/tax/invoices?year=2026", HttpStatus.OK);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.GET, "/api/analytics/products/top-selling", HttpStatus.OK);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.GET, "/api/analytics/tax/summary?year=2026", HttpStatus.FORBIDDEN);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.GET, "/api/analytics/tax/export/excel?year=2026", HttpStatus.FORBIDDEN);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.GET, "/api/analytics/dashboard/kpi", HttpStatus.FORBIDDEN);

        // STAFF_WAREHOUSE xem được /api/analytics/inventory/**, bị chặn ở revenue
        expectStatus(RoleType.STAFF_WAREHOUSE, HttpMethod.GET, "/api/analytics/inventory/summary", HttpStatus.OK);
        expectStatus(RoleType.STAFF_WAREHOUSE, HttpMethod.GET, "/api/analytics/revenue/trend", HttpStatus.FORBIDDEN);

        // MANAGER xem được dashboard, tax summary, system-logs, mining
        expectStatus(RoleType.MANAGER, HttpMethod.GET, "/api/analytics/dashboard/kpi", HttpStatus.OK);
        expectStatus(RoleType.MANAGER, HttpMethod.GET, "/api/analytics/tax/summary?year=2026", HttpStatus.OK);
        expectStatus(RoleType.MANAGER, HttpMethod.GET, "/api/admin/system-logs", HttpStatus.OK);
        expectStatus(RoleType.MANAGER, HttpMethod.GET, "/api/admin/mining/runs", HttpStatus.OK);
        expectStatus(RoleType.ADMIN, HttpMethod.GET, "/api/admin/mining/product-clusters/items", HttpStatus.OK);
        expectStatus(RoleType.MANAGER, HttpMethod.GET, "/api/admin/mining/product-clusters/items", HttpStatus.OK);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.GET, "/api/admin/system-logs", HttpStatus.FORBIDDEN);
        expectStatus(RoleType.STAFF_SALES, HttpMethod.GET, "/api/admin/mining/product-clusters/items", HttpStatus.FORBIDDEN);
        expectStatus(RoleType.CUSTOMER, HttpMethod.GET, "/api/admin/mining/product-clusters/items", HttpStatus.FORBIDDEN);
        expectStatus(RoleType.STAFF_TECH, HttpMethod.GET, "/api/admin/mining/runs", HttpStatus.FORBIDDEN);

        // Recommendation storefront & cart permissions
        expectStatus(null, HttpMethod.GET, "/api/recommendations/for-items?productIds=260,599", HttpStatus.OK);
        expectStatus(null, HttpMethod.GET, "/api/recommendations/for-cart", HttpStatus.UNAUTHORIZED);
        expectStatus(RoleType.CUSTOMER, HttpMethod.GET, "/api/recommendations/for-cart", HttpStatus.OK);
    }

    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    @Import({SecurityConfig.class, GlobalExceptionHandler.class})
    static class TestSecurityWebConfig implements WebMvcConfigurer {

        @Override
        public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
            resolvers.add(new PageableHandlerMethodArgumentResolver());
        }

        @Bean
        JwtService jwtService() {
            return new JwtService(JWT_SECRET, 3_600_000L);
        }

        @Bean
        CustomUserDetailsService customUserDetailsService() {
            return mock(CustomUserDetailsService.class);
        }

        @Bean
        JwtAuthFilter jwtAuthFilter(JwtService jwtService, CustomUserDetailsService customUserDetailsService) {
            return new JwtAuthFilter(jwtService, customUserDetailsService);
        }

        @Bean
        TaxReportController taxReportController() {
            TaxCalculationService taxSvc = mock(TaxCalculationService.class);
            when(taxSvc.calculateTaxSummary(any())).thenReturn(TaxSummaryResponse.builder().taxYear(2026).build());
            when(taxSvc.getTaxInvoices(any(), any())).thenReturn(PageResponse.of(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0)));
            TaxExcelExportService excelSvc = mock(TaxExcelExportService.class);
            return new TaxReportController(taxSvc, excelSvc);
        }

        @Bean
        DashboardAnalyticsController dashboardAnalyticsController() {
            DashboardAnalyticsService svc = mock(DashboardAnalyticsService.class);
            when(svc.getDashboardKpis(any())).thenReturn(DashboardKpiResponse.builder().build());
            return new DashboardAnalyticsController(svc);
        }

        @Bean
        RevenueAnalyticsController revenueAnalyticsController() {
            RevenueAnalyticsService svc = mock(RevenueAnalyticsService.class);
            when(svc.getRevenueAndProfitTrend(any())).thenReturn(List.of());
            return new RevenueAnalyticsController(svc);
        }

        @Bean
        ProductAnalyticsController productAnalyticsController() {
            ProductAnalyticsService svc = mock(ProductAnalyticsService.class);
            when(svc.getTopSellingProducts(any(), anyInt())).thenReturn(List.of());
            return new ProductAnalyticsController(svc);
        }

        @Bean
        InventoryAnalyticsController inventoryAnalyticsController() {
            InventoryAnalyticsService svc = mock(InventoryAnalyticsService.class);
            when(svc.getInventorySummary(any())).thenReturn(InventorySummaryDto.builder().build());
            return new InventoryAnalyticsController(svc);
        }

        @Bean
        SystemLogController systemLogController() {
            SystemLogService svc = mock(SystemLogService.class);
            when(svc.getLogs(any(), any())).thenReturn(PageResponse.of(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0)));
            return new SystemLogController(svc);
        }

        @Bean
        ProductSerialController productSerialController() {
            ProductSerialService svc = mock(ProductSerialService.class);
            when(svc.updateStatus(eq(1L), eq(ProductSerialStatus.IN_STOCK)))
                    .thenReturn(ProductSerialResponse.builder().id(1L).status(ProductSerialStatus.IN_STOCK).build());
            return new ProductSerialController(svc);
        }

        @Bean
        StubSecurityEndpointsController stubSecurityEndpointsController() {
            return new StubSecurityEndpointsController();
        }
    }

    @RestController
    static class StubSecurityEndpointsController {

        @GetMapping({
                "/api/admin/products", "/api/admin/products/{id}",
                "/api/admin/categories", "/api/admin/brands", "/api/admin/suppliers",
                "/api/admin/users", "/api/admin/users/{id}",
                "/api/admin/warranties", "/api/admin/warranty-parts",
                "/api/admin/warranty-requests", "/api/admin/warranty-policies",
                "/api/warranties", "/api/warranties/lookup/{sn}", "/api/warranties/my",
                "/api/deliveries", "/api/deliveries/by-resource/{type}/{id}",
                "/api/admin/mining/runs",
                "/api/admin/mining/product-clusters/items",
                "/api/recommendations/for-items",
                "/api/recommendations/for-cart"
        })
        public String handleGet() {
            return "ok";
        }

        @PostMapping({
                "/api/admin/products", "/api/admin/categories", "/api/admin/brands", "/api/admin/suppliers",
                "/api/admin/users", "/api/admin/warranty-policies", "/api/admin/warranty-requests",
                "/api/deliveries", "/api/purchase-orders"
        })
        @ResponseStatus(HttpStatus.CREATED)
        public String handlePostCreated() {
            return "created";
        }

        @PostMapping({
                "/api/admin/warranties/{id}/extend",
                "/api/admin/warranty-requests/{id}/parts",
                "/api/admin/warranty-requests/{id}/exchange",
                "/api/orders/{id}/assign-serials",
                "/api/orders/{id}/handover"
        })
        public String handlePostOk() {
            return "ok";
        }

        @PutMapping({
                "/api/admin/users/{id}",
                "/api/admin/warranty-requests/{id}/technical",
                "/api/admin/warranty-requests/{reqId}/parts/{partId}/assign-serials"
        })
        public String handlePut() {
            return "ok";
        }

        @PatchMapping({
                "/api/admin/users/{id}/status",
                "/api/admin/warranties/{id}/void",
                "/api/admin/warranty-parts/{id}/status",
                "/api/deliveries/{id}",
                "/api/deliveries/{id}/status"
        })
        public String handlePatch() {
            return "ok";
        }

        @DeleteMapping({
                "/api/admin/users/{id}",
                "/api/admin/warranty-policies/{id}",
                "/api/orders/{id}"
        })
        @ResponseStatus(HttpStatus.NO_CONTENT)
        public void handleDeleteNoContent() {
        }

        @DeleteMapping("/api/admin/warranty-requests/{reqId}/parts/{partId}/serials/{serialId}")
        public String handleDeleteOk() {
            return "ok";
        }
    }
}
