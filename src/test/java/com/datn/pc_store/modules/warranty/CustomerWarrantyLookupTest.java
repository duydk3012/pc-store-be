package com.datn.pc_store.modules.warranty;

import com.datn.pc_store.common.dto.PageResponse;
import com.datn.pc_store.common.exception.BadRequestException;
import com.datn.pc_store.common.exception.GlobalExceptionHandler;
import com.datn.pc_store.common.exception.ResourceNotFoundException;
import com.datn.pc_store.modules.auth.security.CustomUserDetails;
import com.datn.pc_store.modules.brand.entity.Brand;
import com.datn.pc_store.modules.brand.repository.BrandRepository;
import com.datn.pc_store.modules.category.entity.Category;
import com.datn.pc_store.modules.category.repository.CategoryRepository;
import com.datn.pc_store.modules.goodsreceipt.entity.ProductSerial;
import com.datn.pc_store.modules.goodsreceipt.enums.ProductSerialStatus;
import com.datn.pc_store.modules.goodsreceipt.repository.ProductSerialRepository;
import com.datn.pc_store.modules.order.entity.Order;
import com.datn.pc_store.modules.order.entity.OrderItem;
import com.datn.pc_store.modules.order.entity.OrderItemSerial;
import com.datn.pc_store.modules.order.repository.OrderItemRepository;
import com.datn.pc_store.modules.order.repository.OrderItemSerialRepository;
import com.datn.pc_store.modules.product.entity.Product;
import com.datn.pc_store.modules.product.entity.ProductCategory;
import com.datn.pc_store.modules.product.repository.ProductCategoryRepository;
import com.datn.pc_store.modules.product.repository.ProductRepository;
import com.datn.pc_store.modules.user.entity.User;
import com.datn.pc_store.modules.user.enums.RoleType;
import com.datn.pc_store.modules.user.enums.UserStatus;
import com.datn.pc_store.modules.user.repository.UserRepository;
import com.datn.pc_store.modules.warranty.controller.PublicWarrantyController;
import com.datn.pc_store.modules.warranty.dto.CustomerMyWarrantyResponse;
import com.datn.pc_store.modules.warranty.dto.CustomerWarrantyLookupResponse;
import com.datn.pc_store.modules.warranty.entity.Warranty;
import com.datn.pc_store.modules.warranty.entity.WarrantyPart;
import com.datn.pc_store.modules.warranty.entity.WarrantyPartSerial;
import com.datn.pc_store.modules.warranty.entity.WarrantyPolicy;
import com.datn.pc_store.modules.warranty.entity.WarrantyRequest;
import com.datn.pc_store.modules.warranty.enums.WarrantyPartStatus;
import com.datn.pc_store.modules.warranty.enums.WarrantyPartType;
import com.datn.pc_store.modules.warranty.enums.WarrantyRequestStatus;
import com.datn.pc_store.modules.warranty.repository.WarrantyPartRepository;
import com.datn.pc_store.modules.warranty.repository.WarrantyPartSerialRepository;
import com.datn.pc_store.modules.warranty.repository.WarrantyPolicyRepository;
import com.datn.pc_store.modules.warranty.repository.WarrantyRepository;
import com.datn.pc_store.modules.warranty.repository.WarrantyRequestRepository;
import com.datn.pc_store.modules.warranty.service.CustomerWarrantyService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class CustomerWarrantyLookupTest {

    @Mock
    private WarrantyRepository warranties;
    @Mock
    private WarrantyPolicyRepository policies;
    @Mock
    private WarrantyRequestRepository requests;
    @Mock
    private WarrantyPartRepository parts;
    @Mock
    private WarrantyPartSerialRepository partSerials;
    @Mock
    private OrderItemSerialRepository orderItemSerials;
    @Mock
    private OrderItemRepository orderItems;
    @Mock
    private ProductSerialRepository productSerials;
    @Mock
    private ProductRepository products;
    @Mock
    private BrandRepository brands;
    @Mock
    private ProductCategoryRepository productCategories;
    @Mock
    private CategoryRepository categories;
    @Mock
    private UserRepository users;

    @InjectMocks
    private CustomerWarrantyService service;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Tra cứu serial gốc có nhiều policy -> chọn policy ACTIVE dài hạn nhất, che PII và không lộ ghi chú nội bộ")
    void lookupOriginalSerialPrioritizesActivePolicyAndMasksPii() {
        Instant now = Instant.now();
        Instant purchaseDate = now.minus(40, ChronoUnit.DAYS);

        Warranty expiredWarranty = new Warranty();
        expiredWarranty.setId(101L);
        expiredWarranty.setOrderItemSerialId(201L);
        expiredWarranty.setWarrantyPolicyId(301L);
        expiredWarranty.setStartDate(now.minus(35, ChronoUnit.DAYS));
        expiredWarranty.setEndDate(now.minus(5, ChronoUnit.DAYS));
        expiredWarranty.setStatus(true);

        Warranty activeWarranty = new Warranty();
        activeWarranty.setId(102L);
        activeWarranty.setOrderItemSerialId(201L);
        activeWarranty.setWarrantyPolicyId(302L);
        activeWarranty.setStartDate(now.minus(35, ChronoUnit.DAYS));
        activeWarranty.setEndDate(now.plus(330, ChronoUnit.DAYS));
        activeWarranty.setStatus(true);

        WarrantyPolicy p1 = WarrantyPolicy.builder().id(301L).name("BH 30 ngày").durationDays(30).build();
        WarrantyPolicy p2 = WarrantyPolicy.builder().id(302L).name("BH Chính hãng 12 tháng").durationDays(365).build();

        ProductSerial ps = ProductSerial.builder()
                .id(401L)
                .productId(501L)
                .serialNumber("SN-CPU-0100-006")
                .status(ProductSerialStatus.SOLD)
                .build();

        User customer = User.builder()
                .id(601L)
                .fullName("Nguyễn Minh An")
                .phoneNumber("0901234567")
                .build();

        Order order = Order.builder()
                .id(701L)
                .code("DH-2026-0051")
                .userId(601L)
                .build();
        order.setCreatedDate(purchaseDate);

        OrderItem oi = OrderItem.builder().id(801L).order(order).productId(501L).build();
        OrderItemSerial ois = OrderItemSerial.builder().id(201L).orderItemId(801L).productSerialId(401L).build();

        Product product = Product.builder()
                .id(501L)
                .name("Intel Core i5-14600K")
                .code("CPU-0100")
                .brandId(901L)
                .imageUrl("https://cdn.example.com/cpu.jpg")
                .build();
        Brand brand = Brand.builder().id(901L).name("Intel").build();
        ProductCategory pc = ProductCategory.builder().id(1L).productId(501L).categoryId(10002L).primary(true).build();
        Category category = Category.builder().id(10002L).name("CPU").build();

        WarrantyRequest wr = new WarrantyRequest();
        wr.setId(951L);
        wr.setRequestCode("WR-2026-0001");
        wr.setWarrantyId(102L);
        wr.setIssueDescription("Quạt kêu to");
        wr.setInspectionNotes("GHI CHÚ NỘI BỘ KỸ THUẬT KHÔNG ĐƯỢC LỘ");
        wr.setSolution("Vệ sinh và tra keo tản nhiệt mới");
        wr.setStatus(WarrantyRequestStatus.COMPLETED);
        wr.setCreatedDate(now.minus(10, ChronoUnit.DAYS));
        wr.setCompletedAt(now.minus(8, ChronoUnit.DAYS));

        when(warranties.findBySerialNumber("sn-cpu-0100-006")).thenReturn(List.of(expiredWarranty, activeWarranty));
        when(orderItemSerials.findById(201L)).thenReturn(Optional.of(ois));
        when(orderItems.findById(801L)).thenReturn(Optional.of(oi));
        when(productSerials.findById(401L)).thenReturn(Optional.of(ps));
        when(products.findById(501L)).thenReturn(Optional.of(product));
        when(brands.findById(901L)).thenReturn(Optional.of(brand));
        when(productCategories.findByProductIdIn(List.of(501L))).thenReturn(List.of(pc));
        when(categories.findAllById(Set.of(10002L))).thenReturn(List.of(category));
        when(users.findById(601L)).thenReturn(Optional.of(customer));
        when(policies.findAllById(Set.of(301L, 302L))).thenReturn(List.of(p1, p2));
        when(requests.findByWarrantyIdInOrderByCreatedDateAsc(List.of(102L, 101L))).thenReturn(List.of(wr));

        CustomerWarrantyLookupResponse res = service.lookupBySerialNumber("  sn-cpu-0100-006 ");

        assertFalse(res.replacementSerial());
        assertEquals("SN-CPU-0100-006", res.serialNumber());
        assertEquals("ACTIVE", res.status());
        assertTrue(res.active());
        assertEquals("BH Chính hãng 12 tháng", res.policyName());
        assertEquals("CPU", res.categoryName());
        assertEquals("Intel", res.brandName());
        assertEquals(purchaseDate, res.purchaseDate());
        assertEquals("Nguyễn *** An", res.maskedCustomerName());
        assertEquals("090****567", res.maskedCustomerPhone());
        assertEquals("DH-2***051", res.maskedOrderCode());
        assertEquals(2, res.policies().size());
        assertEquals("ACTIVE", res.policies().get(0).status());
        assertEquals("EXPIRED", res.policies().get(1).status());
        assertEquals(1, res.totalRequests());

        String allTimelineText = res.timeline().stream()
                .map(t -> t.title() + " " + t.description() + " " + t.actor())
                .reduce("", String::concat);
        assertFalse(allTimelineText.contains("GHI CHÚ NỘI BỘ"), "Không được lộ inspectionNotes nội bộ");
    }

    @Test
    @DisplayName("Tra cứu serial thay thế (INSTALLED) truy ngược bảo hành gốc và kế thừa thời hạn cũ")
    void lookupReplacementSerialResolvesOriginWarranty() {
        Instant now = Instant.now();

        WarrantyPartSerial wps = new WarrantyPartSerial();
        wps.setId(1L);
        wps.setWarrantyPartId(11L);
        wps.setProductSerialId(402L);

        WarrantyPart wp = new WarrantyPart();
        wp.setId(11L);
        wp.setWarrantyRequestId(951L);
        wp.setType(WarrantyPartType.WARRANTY);
        wp.setStatus(WarrantyPartStatus.INSTALLED);
        wp.setProductId(501L);

        WarrantyRequest wr = new WarrantyRequest();
        wr.setId(951L);
        wr.setRequestCode("WR-2026-0099");
        wr.setWarrantyId(102L);
        wr.setStatus(WarrantyRequestStatus.COMPLETED);
        wr.setCreatedDate(now.minus(3, ChronoUnit.DAYS));
        wr.setCompletedAt(now.minus(2, ChronoUnit.DAYS));

        Warranty originWarranty = new Warranty();
        originWarranty.setId(102L);
        originWarranty.setOrderItemSerialId(201L);
        originWarranty.setWarrantyPolicyId(302L);
        originWarranty.setStartDate(now.minus(60, ChronoUnit.DAYS));
        originWarranty.setEndDate(now.plus(10, ChronoUnit.DAYS));
        originWarranty.setStatus(true);

        ProductSerial originPs = ProductSerial.builder().id(401L).productId(501L).serialNumber("SN-OLD-001").isTerminated(true).build();
        ProductSerial replacementPs = ProductSerial.builder().id(402L).productId(501L).serialNumber("SN-NEW-002").status(ProductSerialStatus.SOLD).build();
        Order order = Order.builder().id(701L).code("DH-2026-0001").userId(601L).build();
        order.setCreatedDate(now.minus(61, ChronoUnit.DAYS));
        OrderItem oi = OrderItem.builder().id(801L).order(order).productId(501L).build();
        OrderItemSerial ois = OrderItemSerial.builder().id(201L).orderItemId(801L).productSerialId(401L).build();

        when(warranties.findBySerialNumber("SN-NEW-002")).thenReturn(List.of());
        when(partSerials.findByReplacementSerialNumber("SN-NEW-002", WarrantyPartStatus.INSTALLED)).thenReturn(List.of(wps));
        when(parts.findById(11L)).thenReturn(Optional.of(wp));
        when(requests.findById(951L)).thenReturn(Optional.of(wr));
        when(warranties.findById(102L)).thenReturn(Optional.of(originWarranty));
        when(warranties.findByOrderItemSerialId(201L)).thenReturn(List.of(originWarranty));
        when(productSerials.findById(402L)).thenReturn(Optional.of(replacementPs));
        when(productSerials.findById(401L)).thenReturn(Optional.of(originPs));
        when(orderItemSerials.findById(201L)).thenReturn(Optional.of(ois));
        when(orderItems.findById(801L)).thenReturn(Optional.of(oi));
        when(products.findById(501L)).thenReturn(Optional.of(Product.builder().id(501L).name("VGA Test").code("VGA-01").build()));
        when(productCategories.findByProductIdIn(List.of(501L))).thenReturn(List.of());
        when(users.findById(601L)).thenReturn(Optional.empty());
        when(policies.findAllById(Set.of(302L))).thenReturn(List.of(WarrantyPolicy.builder().id(302L).name("BH 70 ngày").durationDays(70).build()));
        when(requests.findByWarrantyIdInOrderByCreatedDateAsc(List.of(102L))).thenReturn(List.of(wr));

        CustomerWarrantyLookupResponse res = service.lookupBySerialNumber("SN-NEW-002");

        assertTrue(res.replacementSerial());
        assertEquals("SN-NEW-002", res.serialNumber());
        assertEquals("SN-OLD-001", res.originalSerialNumber());
        assertEquals("WR-2026-0099", res.replacedInRequestCode());
        assertEquals("EXPIRING_SOON", res.status());
        assertTrue(res.active());
        assertEquals(originWarranty.getEndDate(), res.warrantyEndDate());
    }

    @Test
    @DisplayName("Bảo hành bị thu hồi (status=false) trả về trạng thái VOIDED, active=false, remainingDays=0")
    void lookupVoidedWarrantyReturnsVoidedStatus() {
        Instant now = Instant.now();
        Warranty voided = new Warranty();
        voided.setId(105L);
        voided.setOrderItemSerialId(205L);
        voided.setWarrantyPolicyId(302L);
        voided.setStartDate(now.minus(10, ChronoUnit.DAYS));
        voided.setEndDate(now.plus(355, ChronoUnit.DAYS));
        voided.setStatus(false);

        when(warranties.findBySerialNumber("SN-VOID-01")).thenReturn(List.of(voided));
        when(orderItemSerials.findById(205L)).thenReturn(Optional.empty());
        when(policies.findAllById(Set.of(302L))).thenReturn(List.of());
        when(requests.findByWarrantyIdInOrderByCreatedDateAsc(List.of(105L))).thenReturn(List.of());

        CustomerWarrantyLookupResponse res = service.lookupBySerialNumber("SN-VOID-01");

        assertEquals("VOIDED", res.status());
        assertFalse(res.active());
        assertEquals(0L, res.remainingDays());
    }

    @Test
    @DisplayName("Sản phẩm hết bảo hành trả về đầy đủ thông tin bảo hành, chính sách và trạng thái EXPIRED")
    void lookupExpiredWarrantyReturnsFullDetailsAndExpiredStatus() {
        Instant now = Instant.now();
        Instant startDate = now.minus(400, ChronoUnit.DAYS);
        Instant endDate = now.minus(35, ChronoUnit.DAYS);

        Warranty expired = new Warranty();
        expired.setId(110L);
        expired.setOrderItemSerialId(210L);
        expired.setWarrantyPolicyId(310L);
        expired.setStartDate(startDate);
        expired.setEndDate(endDate);
        expired.setStatus(true);

        WarrantyPolicy policy = WarrantyPolicy.builder()
                .id(310L)
                .name("Bảo hành Phụ kiện & Gaming Gear 12 tháng")
                .description("Đổi mới trong 12 tháng")
                .durationDays(365)
                .build();

        ProductSerial ps = ProductSerial.builder()
                .id(410L)
                .productId(510L)
                .serialNumber("SN-KB-0320-EXP01")
                .status(ProductSerialStatus.SOLD)
                .build();

        User customer = User.builder().id(610L).fullName("Nguyễn Minh An").phoneNumber("0901000011").build();
        Order order = Order.builder().id(710L).code("DH-2025-0001").userId(610L).build();
        order.setCreatedDate(startDate);
        OrderItem oi = OrderItem.builder().id(810L).order(order).productId(510L).build();
        OrderItemSerial ois = OrderItemSerial.builder().id(210L).orderItemId(810L).productSerialId(410L).build();

        Product product = Product.builder().id(510L).name("Bàn phím cơ Machenike KG98").code("NC-27975").brandId(910L).build();
        Brand brand = Brand.builder().id(910L).name("Machenike").build();

        when(warranties.findBySerialNumber("SN-KB-0320-EXP01")).thenReturn(List.of(expired));
        when(orderItemSerials.findById(210L)).thenReturn(Optional.of(ois));
        when(orderItems.findById(810L)).thenReturn(Optional.of(oi));
        when(productSerials.findById(410L)).thenReturn(Optional.of(ps));
        when(products.findById(510L)).thenReturn(Optional.of(product));
        when(brands.findById(910L)).thenReturn(Optional.of(brand));
        when(productCategories.findByProductIdIn(List.of(510L))).thenReturn(List.of());
        when(users.findById(610L)).thenReturn(Optional.of(customer));
        when(policies.findAllById(Set.of(310L))).thenReturn(List.of(policy));
        when(requests.findByWarrantyIdInOrderByCreatedDateAsc(List.of(110L))).thenReturn(List.of());

        CustomerWarrantyLookupResponse res = service.lookupBySerialNumber("SN-KB-0320-EXP01");

        assertEquals("EXPIRED", res.status());
        assertFalse(res.active());
        assertEquals(0L, res.remainingDays());
        assertEquals("Bảo hành Phụ kiện & Gaming Gear 12 tháng", res.policyName());
        assertEquals(365, res.durationDays());
        assertEquals(startDate, res.warrantyStartDate());
        assertEquals(endDate, res.warrantyEndDate());
        assertEquals("Bàn phím cơ Machenike KG98", res.productName());
        assertEquals("DH-2***001", res.maskedOrderCode());
        assertEquals(1, res.policies().size());
        assertEquals("EXPIRED", res.policies().get(0).status());
        assertTrue(res.timeline().stream().anyMatch(e -> "EXPIRED".equals(e.type()) && e.title().contains("Hết thời hạn")));
    }

    @Test
    @DisplayName("Sản phẩm đã bán không có chính sách bảo hành trả về NO_WARRANTY kèm thông tin sản phẩm & đơn hàng")
    void lookupSerialWithoutWarrantyWhenSoldReturnsNoWarrantyStatus() {
        Instant purchaseDate = Instant.now().minus(10, ChronoUnit.DAYS);
        ProductSerial ps = ProductSerial.builder()
                .id(35003L)
                .productId(2606L)
                .serialNumber("SN-WIN11-2606-001")
                .status(ProductSerialStatus.SOLD)
                .build();
        User customer = User.builder().id(10011L).fullName("Nguyễn Minh An").phoneNumber("0901000011").build();
        Order order = Order.builder()
                .id(35002L)
                .code("DH-2026-0901")
                .userId(10011L)
                .status(com.datn.pc_store.modules.order.enums.OrderStatus.COMPLETED)
                .build();
        order.setCreatedDate(purchaseDate);
        OrderItem oi = OrderItem.builder().id(35003L).order(order).productId(2606L).build();
        OrderItemSerial ois = OrderItemSerial.builder().id(35003L).orderItemId(35003L).productSerialId(35003L).build();

        Product product = Product.builder().id(2606L).name("Windows Pro 11 64Bit DVD").code("NC-23028").build();

        when(warranties.findBySerialNumber("SN-WIN11-2606-001")).thenReturn(List.of());
        when(partSerials.findByReplacementSerialNumber("SN-WIN11-2606-001", WarrantyPartStatus.INSTALLED)).thenReturn(List.of());
        when(productSerials.findFirstBySerialNumberIgnoreCase("SN-WIN11-2606-001")).thenReturn(Optional.of(ps));
        when(orderItemSerials.findFirstByProductSerialIdOrderByIdDesc(35003L)).thenReturn(Optional.of(ois));
        when(orderItems.findById(35003L)).thenReturn(Optional.of(oi));
        when(products.findById(2606L)).thenReturn(Optional.of(product));
        when(productCategories.findByProductIdIn(List.of(2606L))).thenReturn(List.of());
        when(users.findById(10011L)).thenReturn(Optional.of(customer));

        CustomerWarrantyLookupResponse res = service.lookupBySerialNumber("SN-WIN11-2606-001");

        assertEquals("NO_WARRANTY", res.status());
        assertFalse(res.active());
        assertEquals(0L, res.remainingDays());
        assertEquals(0, res.durationDays());
        assertEquals("Không có bảo hành được kích hoạt", res.policyName());
        assertNull(res.warrantyStartDate());
        assertNull(res.warrantyEndDate());
        assertEquals("Windows Pro 11 64Bit DVD", res.productName());
        assertEquals("DH-2***901", res.maskedOrderCode());
        assertEquals(purchaseDate, res.purchaseDate());
        assertTrue(res.policies().isEmpty());
        assertTrue(res.timeline().isEmpty());
    }

    @Test
    @DisplayName("Serial tồn kho chưa xuất bán trả về NO_WARRANTY kèm thông tin sản phẩm")
    void lookupInStockSerialWithoutWarrantyReturnsProductAndNoWarrantyStatus() {
        ProductSerial ps = ProductSerial.builder()
                .id(30010L)
                .productId(10L)
                .serialNumber("SN-LAP-0010-001")
                .status(ProductSerialStatus.IN_STOCK)
                .build();
        Product product = Product.builder().id(10L).name("Laptop Gigabyte Gaming A16").code("NC-28012").build();

        when(warranties.findBySerialNumber("SN-LAP-0010-001")).thenReturn(List.of());
        when(partSerials.findByReplacementSerialNumber("SN-LAP-0010-001", WarrantyPartStatus.INSTALLED)).thenReturn(List.of());
        when(productSerials.findFirstBySerialNumberIgnoreCase("SN-LAP-0010-001")).thenReturn(Optional.of(ps));
        when(orderItemSerials.findFirstByProductSerialIdOrderByIdDesc(30010L)).thenReturn(Optional.empty());
        when(products.findById(10L)).thenReturn(Optional.of(product));
        when(productCategories.findByProductIdIn(List.of(10L))).thenReturn(List.of());

        CustomerWarrantyLookupResponse res = service.lookupBySerialNumber("SN-LAP-0010-001");

        assertEquals("NO_WARRANTY", res.status());
        assertFalse(res.active());
        assertEquals("Không có bảo hành được kích hoạt", res.policyName());
        assertEquals("Laptop Gigabyte Gaming A16", res.productName());
        assertEquals("", res.maskedOrderCode());
        assertNull(res.purchaseDate());
    }

    @Test
    @DisplayName("Tra cứu serial rỗng ném BadRequestException; serial không tồn tại ném ResourceNotFoundException")
    void lookupInvalidSerialThrowsExpectedExceptions() {
        assertThrows(BadRequestException.class, () -> service.lookupBySerialNumber("   "));

        when(warranties.findBySerialNumber("UNKNOWN-SN")).thenReturn(List.of());
        when(partSerials.findByReplacementSerialNumber("UNKNOWN-SN", WarrantyPartStatus.INSTALLED)).thenReturn(List.of());
        when(productSerials.findFirstBySerialNumberIgnoreCase("UNKNOWN-SN")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.lookupBySerialNumber("UNKNOWN-SN"));
    }

    @Test
    @DisplayName("getMyWarranties lọc theo status/keyword và cập nhật currentSerialNumber khi đã đổi bảo hành")
    void getMyWarrantiesFiltersAndResolvesReplacementSerial() {
        Instant now = Instant.now();
        Warranty w1 = new Warranty();
        w1.setId(1L);
        w1.setOrderItemSerialId(10L);
        w1.setWarrantyPolicyId(20L);
        w1.setStartDate(now.minus(30, ChronoUnit.DAYS));
        w1.setEndDate(now.plus(300, ChronoUnit.DAYS));
        w1.setStatus(true);

        Warranty w2 = new Warranty();
        w2.setId(2L);
        w2.setOrderItemSerialId(11L);
        w2.setWarrantyPolicyId(20L);
        w2.setStartDate(now.minus(400, ChronoUnit.DAYS));
        w2.setEndDate(now.minus(35, ChronoUnit.DAYS));
        w2.setStatus(true);

        Order order = Order.builder().id(100L).code("DH-MINE-01").userId(10011L).build();
        order.setCreatedDate(now.minus(31, ChronoUnit.DAYS));

        OrderItem oi1 = OrderItem.builder().id(50L).order(order).productId(501L).build();
        OrderItem oi2 = OrderItem.builder().id(51L).order(order).productId(502L).build();
        OrderItemSerial ois1 = OrderItemSerial.builder().id(10L).orderItemId(50L).productSerialId(1000L).build();
        OrderItemSerial ois2 = OrderItemSerial.builder().id(11L).orderItemId(51L).productSerialId(1001L).build();

        ProductSerial ps1 = ProductSerial.builder().id(1000L).productId(501L).serialNumber("SN-ORIG-1").build();
        ProductSerial ps2 = ProductSerial.builder().id(1001L).productId(502L).serialNumber("SN-ORIG-2").build();
        ProductSerial psRepl = ProductSerial.builder().id(1002L).productId(501L).serialNumber("SN-REPL-1").build();

        WarrantyRequest wr = new WarrantyRequest();
        wr.setId(900L);
        wr.setWarrantyId(1L);
        wr.setStatus(WarrantyRequestStatus.COMPLETED);
        wr.setCompletedAt(now.minus(5, ChronoUnit.DAYS));

        WarrantyPart wp = new WarrantyPart();
        wp.setId(910L);
        wp.setWarrantyRequestId(900L);
        wp.setType(WarrantyPartType.WARRANTY);
        wp.setStatus(WarrantyPartStatus.INSTALLED);
        wp.setProductId(501L);

        WarrantyPartSerial wps = new WarrantyPartSerial();
        wps.setId(920L);
        wps.setWarrantyPartId(910L);
        wps.setProductSerialId(1002L);

        when(warranties.findAllByCustomerId(10011L)).thenReturn(List.of(w1, w2));
        when(orderItemSerials.findAllById(Set.of(10L, 11L))).thenReturn(List.of(ois1, ois2));
        when(orderItems.findAllById(Set.of(50L, 51L))).thenReturn(List.of(oi1, oi2));
        when(products.findAllById(Set.of(501L, 502L))).thenReturn(List.of(
                Product.builder().id(501L).name("RAM 16GB").code("RAM-16").build(),
                Product.builder().id(502L).name("SSD 512GB").code("SSD-512").build()
        ));
        when(productCategories.findByProductIdIn(Set.of(501L, 502L))).thenReturn(List.of());
        when(policies.findAllById(Set.of(20L))).thenReturn(List.of(WarrantyPolicy.builder().id(20L).name("BH 12T").durationDays(365).build()));
        when(requests.findByWarrantyIdInOrderByCreatedDateAsc(Set.of(1L, 2L))).thenReturn(List.of(wr));
        when(parts.findByWarrantyRequestIdIn(List.of(900L))).thenReturn(List.of(wp));
        when(partSerials.findByWarrantyPartIdIn(List.of(910L))).thenReturn(List.of(wps));
        when(productSerials.findAllById(Set.of(1000L, 1001L, 1002L))).thenReturn(List.of(ps1, ps2, psRepl));

        PageResponse<CustomerMyWarrantyResponse> page = service.getMyWarranties(
                10011L, "SN-REPL-1", "ACTIVE", PageRequest.of(0, 10));

        assertEquals(1, page.getTotalElements());
        CustomerMyWarrantyResponse item = page.getContent().get(0);
        assertEquals("SN-ORIG-1", item.serialNumber());
        assertEquals("SN-REPL-1", item.currentSerialNumber());
        assertEquals("ACTIVE", item.status());
        assertEquals(1L, item.requestsCount());
    }

    @Test
    @DisplayName("PublicWarrantyController phục vụ đúng /lookup/{sn}, /lookup?serialNumber=, /by-serial/{sn} và /my")
    void publicWarrantyControllerEndpointsWork() throws Exception {
        CustomerWarrantyService mockService = org.mockito.Mockito.mock(CustomerWarrantyService.class);
        PublicWarrantyController controller = new PublicWarrantyController(mockService);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        CustomerWarrantyLookupResponse sample = new CustomerWarrantyLookupResponse(
                "SN-DEMO-01", false, "SN-DEMO-01", null,
                1L, "PC Test", "PC-01", null, "ASUS", "PC",
                "DH-1***001", "Nguyễn *** An", "090****123",
                Instant.now(), Instant.now(), Instant.now().plus(100, ChronoUnit.DAYS),
                "BH 12T", 365, true, "ACTIVE", 100L, 0, List.of(), List.of()
        );

        when(mockService.lookupBySerialNumber("SN-DEMO-01")).thenReturn(sample);

        mockMvc.perform(get("/api/warranties/lookup/SN-DEMO-01").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serialNumber").value("SN-DEMO-01"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(get("/api/warranties/lookup").param("serialNumber", "SN-DEMO-01").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serialNumber").value("SN-DEMO-01"));

        mockMvc.perform(get("/api/warranties/by-serial/SN-DEMO-01").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serialNumber").value("SN-DEMO-01"));

        User u = User.builder().id(10011L).username("demo_customer01").role(RoleType.CUSTOMER).status(UserStatus.ACTIVE).build();
        CustomUserDetails principal = new CustomUserDetails(u);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));

        PageResponse<CustomerMyWarrantyResponse> myPage = PageResponse.<CustomerMyWarrantyResponse>builder()
                .content(List.of(new CustomerMyWarrantyResponse(
                        1L, 100L, "DH-100", Instant.now(), "SN-DEMO-01", "SN-DEMO-01",
                        1L, "PC Test", "PC-01", null, "ASUS", "PC",
                        20L, "BH 12T", 365, Instant.now(), Instant.now().plus(100, ChronoUnit.DAYS),
                        true, "ACTIVE", 100L, 0L
                )))
                .pageNumber(0)
                .pageSize(10)
                .totalElements(1)
                .totalPages(1)
                .first(true)
                .last(true)
                .empty(false)
                .build();

        when(mockService.getMyWarranties(eq(10011L), isNull(), isNull(), any())).thenReturn(myPage);

        mockMvc.perform(get("/api/warranties/my").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].serialNumber").value("SN-DEMO-01"));
    }
}
