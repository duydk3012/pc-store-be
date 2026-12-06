package com.datn.pc_store.modules.warranty;

import com.datn.pc_store.common.dto.PageResponse;
import com.datn.pc_store.modules.analytics.dto.request.TaxReportFilterRequest;
import com.datn.pc_store.modules.analytics.dto.response.TaxInvoiceDetailDto;
import com.datn.pc_store.modules.analytics.repository.AnalyticsTaxRepository;
import com.datn.pc_store.modules.analytics.service.TaxCalculationService;
import com.datn.pc_store.modules.brand.repository.BrandRepository;
import com.datn.pc_store.modules.category.repository.CategoryRepository;
import com.datn.pc_store.modules.goodsreceipt.entity.ProductSerial;
import com.datn.pc_store.modules.goodsreceipt.enums.ProductSerialStatus;
import com.datn.pc_store.modules.goodsreceipt.repository.ProductSerialRepository;
import com.datn.pc_store.modules.order.entity.Invoice;
import com.datn.pc_store.modules.order.enums.InvoiceStatus;
import com.datn.pc_store.modules.order.repository.InvoiceRepository;
import com.datn.pc_store.modules.order.repository.OrderItemRepository;
import com.datn.pc_store.modules.order.repository.OrderItemSerialRepository;
import com.datn.pc_store.modules.order.repository.OrderRepository;
import com.datn.pc_store.modules.order.service.InvoiceService;
import com.datn.pc_store.modules.product.entity.Product;
import com.datn.pc_store.modules.product.repository.ProductCategoryRepository;
import com.datn.pc_store.modules.product.repository.ProductRepository;
import com.datn.pc_store.modules.product.service.ProductStockService;
import com.datn.pc_store.modules.systemlog.event.SystemLogPublisher;
import com.datn.pc_store.modules.user.entity.User;
import com.datn.pc_store.modules.user.repository.UserRepository;
import com.datn.pc_store.modules.warranty.dto.AdminWarrantyRequestResponse;
import com.datn.pc_store.modules.warranty.dto.TechnicalHandlingUpdateRequest;
import com.datn.pc_store.modules.warranty.entity.WarrantyPart;
import com.datn.pc_store.modules.warranty.entity.WarrantyPartSerial;
import com.datn.pc_store.modules.warranty.entity.WarrantyRequest;
import com.datn.pc_store.modules.warranty.enums.WarrantyPartStatus;
import com.datn.pc_store.modules.warranty.enums.WarrantyPartType;
import com.datn.pc_store.modules.warranty.enums.WarrantyRequestStatus;
import com.datn.pc_store.modules.warranty.repository.WarrantyPartRepository;
import com.datn.pc_store.modules.warranty.repository.WarrantyPartSerialRepository;
import com.datn.pc_store.modules.warranty.repository.WarrantyPolicyRepository;
import com.datn.pc_store.modules.warranty.repository.WarrantyRepository;
import com.datn.pc_store.modules.warranty.repository.WarrantyRequestRepository;
import com.datn.pc_store.modules.warranty.service.AdminWarrantyService;
import com.datn.pc_store.modules.warranty.service.WarrantyRequestService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WarrantyInvoiceFlowTest {

    @Mock private WarrantyRepository warranties;
    @Mock private WarrantyPolicyRepository policies;
    @Mock private WarrantyRequestRepository requests;
    @Mock private WarrantyPartRepository parts;
    @Mock private WarrantyPartSerialRepository partSerials;
    @Mock private OrderItemSerialRepository orderItemSerials;
    @Mock private OrderItemRepository orderItems;
    @Mock private OrderRepository orders;
    @Mock private ProductSerialRepository productSerials;
    @Mock private ProductRepository products;
    @Mock private BrandRepository brands;
    @Mock private ProductCategoryRepository productCategories;
    @Mock private CategoryRepository categories;
    @Mock private UserRepository users;
    @Mock private WarrantyRequestService warrantyRequestService;
    @Mock private InvoiceRepository invoiceRepository;
    @Mock private SystemLogPublisher systemLogPublisher;
    @Mock private ProductStockService productStockService;
    @Mock private AnalyticsTaxRepository taxRepository;

    private InvoiceService invoiceService;
    private AdminWarrantyService adminWarrantyService;
    private TaxCalculationService taxCalculationService;

    @BeforeEach
    void setUp() {
        invoiceService = new InvoiceService(invoiceRepository);
        adminWarrantyService = new AdminWarrantyService(
                warranties,
                policies,
                requests,
                parts,
                partSerials,
                orderItemSerials,
                orderItems,
                orders,
                productSerials,
                products,
                brands,
                productCategories,
                categories,
                users,
                warrantyRequestService,
                invoiceService,
                invoiceRepository,
                systemLogPublisher,
                productStockService
        );
        taxCalculationService = new TaxCalculationService(taxRepository);
    }

    @Test
    @DisplayName("Hoàn tất phiếu bảo hành 0đ không có linh kiện -> vẫn xuất Invoice 0đ (PAID) và không kích hoạt bảo hành mới")
    void completedZeroCostWarrantyWithoutPartsIssuesZeroInvoice() {
        WarrantyRequest req = new WarrantyRequest();
        req.setId(10L);
        req.setRequestCode("WR-2026-ZERO");
        req.setWarrantyId(null);
        req.setCustomerId(10011L);
        req.setTechnicianId(10007L);
        req.setStatus(WarrantyRequestStatus.IN_PROGRESS);
        req.setTotalCost(0L);

        when(requests.findById(10L)).thenReturn(Optional.of(req));
        when(requests.save(any(WarrantyRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(parts.findByWarrantyRequestId(10L)).thenReturn(List.of());
        when(users.findById(anyLong())).thenReturn(Optional.of(buildUser(10011L, "Nguyễn Văn An", "0901234567")));

        AtomicReference<Invoice> storedInvoice = new AtomicReference<>();
        when(invoiceRepository.findFirstByWarrantyRequestIdOrderByCreatedDateDesc(10L))
                .thenAnswer(inv -> Optional.ofNullable(storedInvoice.get()));
        when(invoiceRepository.existsByCode(anyString())).thenReturn(false);
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> {
            Invoice saved = inv.getArgument(0);
            saved.setId(9001L);
            storedInvoice.set(saved);
            return saved;
        });

        TechnicalHandlingUpdateRequest input = new TechnicalHandlingUpdateRequest(
                10007L,
                null,
                "Vệ sinh tản nhiệt sạch sẽ",
                "MANUFACTURER",
                "Vệ sinh miễn phí, bàn giao máy",
                WarrantyRequestStatus.COMPLETED
        );

        AdminWarrantyRequestResponse response = adminWarrantyService.updateTechnicalHandling(10L, input);

        assertEquals(WarrantyRequestStatus.COMPLETED, response.status());
        assertEquals(0L, response.totalCost());
        assertEquals(9001L, response.invoiceId());
        assertNotNull(response.invoiceCode());
        assertTrue(response.invoiceCode().startsWith("HD-"));

        Invoice savedInv = storedInvoice.get();
        assertNotNull(savedInv);
        assertNull(savedInv.getOrderId());
        assertEquals(10L, savedInv.getWarrantyRequestId());
        assertEquals(0L, savedInv.getTotalAmount());
        assertEquals(0L, savedInv.getDiscountAmount());
        assertEquals(0L, savedInv.getAmount());
        assertEquals(InvoiceStatus.PAID, savedInv.getStatus());

        verify(warranties, never()).save(any());
    }

    @Test
    @DisplayName("Hoàn tất phiếu bảo hành miễn phí 100% có thay linh kiện -> xuất Invoice 0đ kèm giá gốc và chiết khấu 100%")
    void completedFullWarrantyPartIssuesZeroInvoiceWithDiscountBreakdown() {
        WarrantyRequest req = new WarrantyRequest();
        req.setId(11L);
        req.setRequestCode("WR-2026-100PCT");
        req.setWarrantyId(null);
        req.setCustomerId(10011L);
        req.setStatus(WarrantyRequestStatus.IN_PROGRESS);

        WarrantyPart p1 = new WarrantyPart();
        p1.setId(101L);
        p1.setWarrantyRequestId(11L);
        p1.setType(WarrantyPartType.WARRANTY);
        p1.setProductId(50L);
        p1.setQuantity(1);
        p1.setOriginalPrice(2_500_000L);
        p1.setWarrantyCoveragePercent(100);
        p1.setUnitCost(0L);
        p1.setStatus(WarrantyPartStatus.RESERVED);

        WarrantyPartSerial wps = new WarrantyPartSerial();
        wps.setWarrantyPartId(101L);
        wps.setProductSerialId(501L);

        ProductSerial serial = new ProductSerial();
        serial.setId(501L);
        serial.setSerialNumber("SN-SPARE-501");
        serial.setStatus(ProductSerialStatus.USING_BY_TECHNICAL);

        when(requests.findById(11L)).thenReturn(Optional.of(req));
        when(requests.save(any(WarrantyRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(parts.findByWarrantyRequestId(11L)).thenReturn(List.of(p1));
        when(parts.save(any(WarrantyPart.class))).thenAnswer(inv -> inv.getArgument(0));
        when(partSerials.findByWarrantyPartIdIn(List.of(101L))).thenReturn(List.of(wps));
        when(partSerials.findByWarrantyPartId(101L)).thenReturn(List.of(wps));
        when(productSerials.findById(501L)).thenReturn(Optional.of(serial));
        when(productSerials.save(any(ProductSerial.class))).thenAnswer(inv -> inv.getArgument(0));
        when(products.findById(50L)).thenReturn(Optional.of(buildProduct(50L, "RAM DDR5", "RAM-50")));
        when(users.findById(anyLong())).thenReturn(Optional.of(buildUser(10011L, "Trần Bình", "0911223344")));

        AtomicReference<Invoice> storedInvoice = new AtomicReference<>();
        when(invoiceRepository.findFirstByWarrantyRequestIdOrderByCreatedDateDesc(11L))
                .thenAnswer(inv -> Optional.ofNullable(storedInvoice.get()));
        when(invoiceRepository.existsByCode(anyString())).thenReturn(false);
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> {
            Invoice saved = inv.getArgument(0);
            saved.setId(9002L);
            storedInvoice.set(saved);
            return saved;
        });

        AdminWarrantyRequestResponse response = adminWarrantyService.updateTechnicalHandling(
                11L,
                new TechnicalHandlingUpdateRequest(10007L, null, "Lỗi RAM", "MANUFACTURER", "Đổi mới RAM", WarrantyRequestStatus.COMPLETED)
        );

        assertEquals(WarrantyPartStatus.INSTALLED, p1.getStatus());
        assertEquals(ProductSerialStatus.SOLD, serial.getStatus());
        assertEquals(0L, response.totalCost());
        assertEquals(9002L, response.invoiceId());

        Invoice savedInv = storedInvoice.get();
        assertNotNull(savedInv);
        assertEquals(2_500_000L, savedInv.getTotalAmount());
        assertEquals(2_500_000L, savedInv.getDiscountAmount());
        assertEquals(0L, savedInv.getAmount());
        assertEquals(InvoiceStatus.PAID, savedInv.getStatus());
    }

    @Test
    @DisplayName("Hoàn tất phiếu kết hợp (WARRANTY 50% + REPAIR + UPGRADE, loại bỏ CANCELLED) -> tính đúng totalAmount/discount/amount")
    void completedMixedPartsCalculatesTotalsIssuesInvoiceAndMarksSerialsSold() {
        WarrantyRequest req = new WarrantyRequest();
        req.setId(12L);
        req.setRequestCode("WR-2026-MIX");
        req.setWarrantyId(null);
        req.setCustomerId(10011L);
        req.setStatus(WarrantyRequestStatus.IN_PROGRESS);

        WarrantyPart pWarranty50 = new WarrantyPart();
        pWarranty50.setId(201L);
        pWarranty50.setWarrantyRequestId(12L);
        pWarranty50.setType(WarrantyPartType.WARRANTY);
        pWarranty50.setProductId(61L);
        pWarranty50.setQuantity(1);
        pWarranty50.setOriginalPrice(2_000_000L);
        pWarranty50.setWarrantyCoveragePercent(50);
        pWarranty50.setUnitCost(1_000_000L);
        pWarranty50.setStatus(WarrantyPartStatus.RESERVED);

        WarrantyPart pRepair = new WarrantyPart();
        pRepair.setId(202L);
        pRepair.setWarrantyRequestId(12L);
        pRepair.setType(WarrantyPartType.REPAIR);
        pRepair.setProductId(null);
        pRepair.setQuantity(1);
        pRepair.setOriginalPrice(0L);
        pRepair.setWarrantyCoveragePercent(0);
        pRepair.setUnitCost(200_000L);
        pRepair.setStatus(WarrantyPartStatus.PENDING);

        WarrantyPart pUpgrade = new WarrantyPart();
        pUpgrade.setId(203L);
        pUpgrade.setWarrantyRequestId(12L);
        pUpgrade.setType(WarrantyPartType.UPGRADE);
        pUpgrade.setProductId(62L);
        pUpgrade.setQuantity(1);
        pUpgrade.setOriginalPrice(3_000_000L);
        pUpgrade.setWarrantyCoveragePercent(0);
        pUpgrade.setUnitCost(3_000_000L);
        pUpgrade.setStatus(WarrantyPartStatus.RESERVED);

        WarrantyPart pCancelled = new WarrantyPart();
        pCancelled.setId(204L);
        pCancelled.setWarrantyRequestId(12L);
        pCancelled.setType(WarrantyPartType.UPGRADE);
        pCancelled.setProductId(62L);
        pCancelled.setQuantity(1);
        pCancelled.setOriginalPrice(999_000L);
        pCancelled.setUnitCost(999_000L);
        pCancelled.setStatus(WarrantyPartStatus.CANCELLED);

        WarrantyPartSerial wps1 = new WarrantyPartSerial();
        wps1.setWarrantyPartId(201L);
        wps1.setProductSerialId(601L);

        WarrantyPartSerial wps2 = new WarrantyPartSerial();
        wps2.setWarrantyPartId(203L);
        wps2.setProductSerialId(602L);

        ProductSerial ps1 = new ProductSerial();
        ps1.setId(601L);
        ps1.setSerialNumber("SN-601");
        ps1.setStatus(ProductSerialStatus.USING_BY_TECHNICAL);

        ProductSerial ps2 = new ProductSerial();
        ps2.setId(602L);
        ps2.setSerialNumber("SN-602");
        ps2.setStatus(ProductSerialStatus.USING_BY_TECHNICAL);

        when(requests.findById(12L)).thenReturn(Optional.of(req));
        when(requests.save(any(WarrantyRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(parts.findByWarrantyRequestId(12L)).thenReturn(List.of(pWarranty50, pRepair, pUpgrade, pCancelled));
        when(parts.save(any(WarrantyPart.class))).thenAnswer(inv -> inv.getArgument(0));
        when(partSerials.findByWarrantyPartIdIn(anyList())).thenReturn(List.of(wps1, wps2));
        when(partSerials.findByWarrantyPartId(anyLong())).thenReturn(List.of());
        when(productSerials.findById(601L)).thenReturn(Optional.of(ps1));
        when(productSerials.findById(602L)).thenReturn(Optional.of(ps2));
        when(productSerials.save(any(ProductSerial.class))).thenAnswer(inv -> inv.getArgument(0));
        when(products.findById(anyLong())).thenReturn(Optional.of(buildProduct(61L, "Linh kiện PC", "PART-61")));
        when(users.findById(anyLong())).thenReturn(Optional.of(buildUser(10011L, "Lê Minh", "0988776655")));

        AtomicReference<Invoice> storedInvoice = new AtomicReference<>();
        when(invoiceRepository.findFirstByWarrantyRequestIdOrderByCreatedDateDesc(12L))
                .thenAnswer(inv -> Optional.ofNullable(storedInvoice.get()));
        when(invoiceRepository.existsByCode(anyString())).thenReturn(false);
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> {
            Invoice saved = inv.getArgument(0);
            saved.setId(9003L);
            storedInvoice.set(saved);
            return saved;
        });

        AdminWarrantyRequestResponse response = adminWarrantyService.updateTechnicalHandling(
                12L,
                new TechnicalHandlingUpdateRequest(10007L, null, "Thay & nâng cấp", "USER_DAMAGE", "Hoàn tất", WarrantyRequestStatus.COMPLETED)
        );

        assertEquals(4_200_000L, response.totalCost());
        assertEquals(WarrantyPartStatus.INSTALLED, pWarranty50.getStatus());
        assertEquals(WarrantyPartStatus.INSTALLED, pRepair.getStatus());
        assertEquals(WarrantyPartStatus.INSTALLED, pUpgrade.getStatus());
        assertEquals(WarrantyPartStatus.CANCELLED, pCancelled.getStatus());
        assertEquals(ProductSerialStatus.SOLD, ps1.getStatus());
        assertEquals(ProductSerialStatus.SOLD, ps2.getStatus());

        Invoice savedInv = storedInvoice.get();
        assertNotNull(savedInv);
        assertEquals(5_200_000L, savedInv.getTotalAmount());
        assertEquals(1_000_000L, savedInv.getDiscountAmount());
        assertEquals(4_200_000L, savedInv.getAmount());
        assertEquals(InvoiceStatus.PAID, savedInv.getStatus());
        verify(warranties, never()).save(any());
    }

    @Test
    @DisplayName("Idempotent: Phiếu đã có hóa đơn hợp lệ -> không phát hành trùng, và REJECTED -> hủy hóa đơn cũ")
    void idempotentCreationAndCancelOnRejected() {
        WarrantyRequest req = new WarrantyRequest();
        req.setId(13L);
        req.setRequestCode("WR-2026-IDEM");
        req.setStatus(WarrantyRequestStatus.COMPLETED);
        req.setCompletedAt(Instant.now());

        Invoice existing = Invoice.builder()
                .id(9004L)
                .code("HD-EXISTING-004")
                .warrantyRequestId(13L)
                .status(InvoiceStatus.PAID)
                .amount(500_000L)
                .build();

        when(invoiceRepository.findFirstByWarrantyRequestIdOrderByCreatedDateDesc(13L))
                .thenReturn(Optional.of(existing));

        Invoice result = invoiceService.createInvoiceForCompletedWarrantyRequest(req, List.of());
        assertEquals("HD-EXISTING-004", result.getCode());
        verify(invoiceRepository, never()).save(any(Invoice.class));

        // Kiểm tra REJECTED hủy hóa đơn + hoàn trả serial
        WarrantyPart reservedPart = new WarrantyPart();
        reservedPart.setId(301L);
        reservedPart.setWarrantyRequestId(13L);
        reservedPart.setStatus(WarrantyPartStatus.RESERVED);

        WarrantyPartSerial wps = new WarrantyPartSerial();
        wps.setWarrantyPartId(301L);
        wps.setProductSerialId(701L);

        ProductSerial serial = new ProductSerial();
        serial.setId(701L);
        serial.setStatus(ProductSerialStatus.USING_BY_TECHNICAL);

        when(requests.findById(13L)).thenReturn(Optional.of(req));
        when(requests.save(any(WarrantyRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(parts.findByWarrantyRequestId(13L)).thenReturn(List.of(reservedPart));
        when(parts.save(any(WarrantyPart.class))).thenAnswer(inv -> inv.getArgument(0));
        when(partSerials.findByWarrantyPartIdIn(List.of(301L))).thenReturn(List.of(wps));
        when(productSerials.findById(701L)).thenReturn(Optional.of(serial));
        when(productSerials.save(any(ProductSerial.class))).thenAnswer(inv -> inv.getArgument(0));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

        // Đưa phiếu về IN_PROGRESS trước khi test chuyển sang REJECTED (phiếu COMPLETED đã khóa chỉnh sửa)
        req.setStatus(WarrantyRequestStatus.IN_PROGRESS);
        AdminWarrantyRequestResponse rejectedRes = adminWarrantyService.updateTechnicalHandling(
                13L,
                new TechnicalHandlingUpdateRequest(null, null, "Từ chối bảo hành", "USER_DAMAGE", "Hủy", WarrantyRequestStatus.REJECTED)
        );

        assertEquals(WarrantyRequestStatus.REJECTED, rejectedRes.status());
        assertEquals(0L, rejectedRes.totalCost());
        assertNull(rejectedRes.invoiceCode());
        assertEquals(ProductSerialStatus.IN_STOCK, serial.getStatus());
        assertEquals(WarrantyPartStatus.CANCELLED, reservedPart.getStatus());

        ArgumentCaptor<Invoice> invCaptor = ArgumentCaptor.forClass(Invoice.class);
        verify(invoiceRepository).save(invCaptor.capture());
        assertEquals(InvoiceStatus.CANCELED, invCaptor.getValue().getStatus());
    }

    @Test
    @DisplayName("TaxCalculationService map đầy đủ cả hóa đơn ORDER lẫn WARRANTY (kể cả 0đ) và tương thích row 10 cột")
    void taxCalculationServiceMapsOrderAndWarrantyRowsIncludingZeroAmount() {
        when(taxRepository.queryRevenueAndCountBetween(any(Instant.class), any(Instant.class)))
                .thenReturn(Collections.singletonList(new Object[]{5_000_000L, 3L}));
        when(taxRepository.countTaxInvoicesBetween(any(Instant.class), any(Instant.class)))
                .thenReturn(3L);

        Timestamp now = Timestamp.from(Instant.now());
        List<Object[]> rows = List.of(
                new Object[]{1L, "HD-ORD-01", now, "DH-2026-0001", "Nguyễn A", "0901", 5_000_000L, 0L, 5_000_000L, 2, "ORDER", 100L, null},
                new Object[]{2L, "HD-WR-02", now, "WR-2026-0001", "Trần B", "0902", 2_500_000L, 2_500_000L, 0L, 2, "WARRANTY", null, 30001L},
                new Object[]{3L, "HD-LEG-03", now, "DH-2026-0002", "Lê C", "0903", 1_000_000L, 0L, 1_000_000L, 2}
        );
        when(taxRepository.queryTaxInvoicesPaged(any(Instant.class), any(Instant.class), any()))
                .thenReturn(rows);

        PageResponse<TaxInvoiceDetailDto> page = taxCalculationService.getTaxInvoices(
                TaxReportFilterRequest.builder().year(2026).build(),
                PageRequest.of(0, 10)
        );

        assertEquals(3, page.getTotalElements());
        assertEquals(3, page.getContent().size());

        TaxInvoiceDetailDto orderDto = page.getContent().get(0);
        assertEquals("ORDER", orderDto.getSourceType());
        assertEquals(100L, orderDto.getOrderId());
        assertNull(orderDto.getWarrantyRequestId());

        TaxInvoiceDetailDto warrantyDto = page.getContent().get(1);
        assertEquals("WARRANTY", warrantyDto.getSourceType());
        assertNull(warrantyDto.getOrderId());
        assertEquals(30001L, warrantyDto.getWarrantyRequestId());
        assertEquals("WR-2026-0001", warrantyDto.getOrderCode());
        assertEquals(0L, warrantyDto.getAmount());
        assertEquals(2_500_000L, warrantyDto.getDiscountAmount());

        TaxInvoiceDetailDto legacyDto = page.getContent().get(2);
        assertEquals("ORDER", legacyDto.getSourceType());
        assertNull(legacyDto.getWarrantyRequestId());
    }

    private User buildUser(Long id, String fullName, String phone) {
        User u = new User();
        u.setId(id);
        u.setFullName(fullName);
        u.setPhoneNumber(phone);
        u.setEmail("test@pcstore.vn");
        return u;
    }

    private Product buildProduct(Long id, String name, String code) {
        Product p = new Product();
        p.setId(id);
        p.setName(name);
        p.setCode(code);
        p.setPrice(1_000_000L);
        return p;
    }
}
