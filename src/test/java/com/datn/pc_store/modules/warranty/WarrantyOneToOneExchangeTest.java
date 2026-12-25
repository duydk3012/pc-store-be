package com.datn.pc_store.modules.warranty;

import com.datn.pc_store.common.exception.BadRequestException;
import com.datn.pc_store.modules.brand.repository.BrandRepository;
import com.datn.pc_store.modules.category.repository.CategoryRepository;
import com.datn.pc_store.modules.delivery.enums.DeliveryStatus;
import com.datn.pc_store.modules.delivery.handler.PurchaseReturnDeliveryHandler;
import com.datn.pc_store.modules.delivery.service.DeliveryService;
import com.datn.pc_store.modules.goodsreceipt.entity.GoodsReceipt;
import com.datn.pc_store.modules.goodsreceipt.entity.ProductSerial;
import com.datn.pc_store.modules.goodsreceipt.entity.ReceiptItem;
import com.datn.pc_store.modules.goodsreceipt.enums.ProductSerialStatus;
import com.datn.pc_store.modules.goodsreceipt.mapper.GoodsReceiptMapper;
import com.datn.pc_store.modules.goodsreceipt.repository.ProductSerialRepository;
import com.datn.pc_store.modules.goodsreceipt.service.ProductSerialService;
import com.datn.pc_store.modules.order.entity.Invoice;
import com.datn.pc_store.modules.order.entity.Order;
import com.datn.pc_store.modules.order.entity.OrderItem;
import com.datn.pc_store.modules.order.entity.OrderItemSerial;
import com.datn.pc_store.modules.order.enums.OrderStatus;
import com.datn.pc_store.modules.order.enums.OrderType;
import com.datn.pc_store.modules.order.mapper.OrderMapper;
import com.datn.pc_store.modules.order.repository.InvoiceRepository;
import com.datn.pc_store.modules.order.repository.OrderItemRepository;
import com.datn.pc_store.modules.order.repository.OrderItemSerialRepository;
import com.datn.pc_store.modules.order.repository.OrderRepository;
import com.datn.pc_store.modules.order.service.InvoiceService;
import com.datn.pc_store.modules.order.service.OrderSerialService;
import com.datn.pc_store.modules.order.service.OrderService;
import com.datn.pc_store.modules.payment.repository.PaymentRepository;
import com.datn.pc_store.modules.payment.service.PaymentService;
import com.datn.pc_store.modules.product.entity.Product;
import com.datn.pc_store.modules.product.repository.BuildingPcRepository;
import com.datn.pc_store.modules.product.repository.ProductCategoryRepository;
import com.datn.pc_store.modules.product.repository.ProductRepository;
import com.datn.pc_store.modules.product.service.ProductStockService;
import com.datn.pc_store.modules.purchaseorder.entity.PurchaseOrder;
import com.datn.pc_store.modules.purchaseorder.repository.PurchaseOrderRepository;
import com.datn.pc_store.modules.purchasereturn.dto.PurchaseReturnCreateRequest;
import com.datn.pc_store.modules.purchasereturn.dto.PurchaseReturnItemResponse;
import com.datn.pc_store.modules.purchasereturn.dto.PurchaseReturnResponse;
import com.datn.pc_store.modules.purchasereturn.entity.PurchaseReturn;
import com.datn.pc_store.modules.purchasereturn.entity.PurchaseReturnItem;
import com.datn.pc_store.modules.purchasereturn.enums.PurchaseReturnStatus;
import com.datn.pc_store.modules.purchasereturn.mapper.PurchaseReturnMapper;
import com.datn.pc_store.modules.purchasereturn.repository.PurchaseReturnItemRepository;
import com.datn.pc_store.modules.purchasereturn.repository.PurchaseReturnRepository;
import com.datn.pc_store.modules.purchasereturn.service.PurchaseReturnService;
import com.datn.pc_store.modules.suppliers.entity.Supplier;
import com.datn.pc_store.modules.suppliers.repository.SupplierRepository;
import com.datn.pc_store.modules.systemlog.event.SystemLogPublisher;
import com.datn.pc_store.modules.user.entity.User;
import com.datn.pc_store.modules.user.repository.UserRepository;
import com.datn.pc_store.modules.warranty.dto.AdminWarrantyRequestResponse;
import com.datn.pc_store.modules.warranty.dto.AdminWarrantyResponse;
import com.datn.pc_store.modules.warranty.dto.CustomerWarrantyLookupResponse;
import com.datn.pc_store.modules.warranty.dto.TechnicalHandlingUpdateRequest;
import com.datn.pc_store.modules.warranty.dto.WarrantyExchangeRequest;
import com.datn.pc_store.modules.warranty.dto.WarrantyPartAssignSerialsRequest;
import com.datn.pc_store.modules.warranty.dto.WarrantyRequestCreateRequest;
import com.datn.pc_store.modules.warranty.entity.Warranty;
import com.datn.pc_store.modules.warranty.entity.WarrantyPart;
import com.datn.pc_store.modules.warranty.entity.WarrantyPartSerial;
import com.datn.pc_store.modules.warranty.entity.WarrantyRequest;
import com.datn.pc_store.modules.warranty.enums.WarrantyFaultType;
import com.datn.pc_store.modules.warranty.enums.WarrantyPartStatus;
import com.datn.pc_store.modules.warranty.enums.WarrantyPartType;
import com.datn.pc_store.modules.warranty.enums.WarrantyRequestStatus;
import com.datn.pc_store.modules.warranty.enums.WarrantyResolutionType;
import com.datn.pc_store.modules.warranty.repository.WarrantyPartRepository;
import com.datn.pc_store.modules.warranty.repository.WarrantyPartSerialRepository;
import com.datn.pc_store.modules.warranty.repository.WarrantyPolicyRepository;
import com.datn.pc_store.modules.warranty.repository.WarrantyRepository;
import com.datn.pc_store.modules.warranty.repository.WarrantyRequestRepository;
import com.datn.pc_store.modules.warranty.service.AdminWarrantyService;
import com.datn.pc_store.modules.warranty.service.CustomerWarrantyService;
import com.datn.pc_store.modules.warranty.service.WarrantyActivationService;
import com.datn.pc_store.modules.warranty.service.WarrantyRequestService;
import com.datn.pc_store.modules.warranty.service.WarrantyTerminationService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WarrantyOneToOneExchangeTest {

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
    @Mock private EntityManager entityManager;
    @Mock private InvoiceRepository invoiceRepository;
    @Mock private SystemLogPublisher systemLogPublisher;
    @Mock private ProductStockService productStockService;

    // Cross-module mocks
    @Mock private GoodsReceiptMapper goodsReceiptMapper;
    @Mock private SupplierRepository supplierRepository;
    @Mock private PurchaseReturnRepository purchaseReturnRepository;
    @Mock private PurchaseReturnItemRepository purchaseReturnItemRepository;
    @Mock private PurchaseOrderRepository purchaseOrderRepository;
    @Mock private PurchaseReturnMapper purchaseReturnMapper;
    @Mock private DeliveryService deliveryService;
    @Mock private BuildingPcRepository buildingPcRepository;
    @Mock private OrderMapper orderMapper;
    @Mock private OrderSerialService orderSerialService;
    @Mock private WarrantyActivationService warrantyActivationService;
    @Mock private PaymentService paymentService;
    @Mock private PaymentRepository paymentRepository;

    private InvoiceService invoiceService;
    private WarrantyRequestService warrantyRequestService;
    private AdminWarrantyService adminWarrantyService;
    private CustomerWarrantyService customerWarrantyService;
    private ProductSerialService productSerialService;
    private WarrantyTerminationService warrantyTerminationService;
    private PurchaseReturnService purchaseReturnService;
    private PurchaseReturnDeliveryHandler purchaseReturnDeliveryHandler;
    private OrderService orderService;

    @BeforeEach
    void setUp() {
        invoiceService = new InvoiceService(invoiceRepository);
        warrantyRequestService = new WarrantyRequestService(
                warranties,
                requests,
                orderItemSerials,
                productSerials,
                products,
                users,
                entityManager,
                systemLogPublisher,
                productStockService
        );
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
        customerWarrantyService = new CustomerWarrantyService(
                warranties,
                policies,
                requests,
                parts,
                partSerials,
                orderItemSerials,
                orderItems,
                productSerials,
                products,
                brands,
                productCategories,
                categories,
                users
        );
        productSerialService = new ProductSerialService(
                productSerials,
                goodsReceiptMapper,
                products,
                supplierRepository,
                systemLogPublisher,
                orderItemSerials,
                requests,
                productStockService
        );
        warrantyTerminationService = new WarrantyTerminationService(
                warranties,
                requests,
                orderItemSerials,
                productSerials,
                systemLogPublisher
        );
        purchaseReturnService = new PurchaseReturnService(
                purchaseReturnRepository,
                purchaseReturnItemRepository,
                productSerials,
                purchaseOrderRepository,
                supplierRepository,
                products,
                purchaseReturnMapper,
                entityManager,
                deliveryService,
                systemLogPublisher,
                warrantyTerminationService
        );
        purchaseReturnDeliveryHandler = new PurchaseReturnDeliveryHandler(
                purchaseReturnRepository,
                systemLogPublisher,
                warrantyTerminationService
        );
        orderService = new OrderService(
                orders,
                deliveryService,
                orderItemSerials,
                productSerials,
                users,
                products,
                buildingPcRepository,
                orderMapper,
                orderSerialService,
                warrantyActivationService,
                invoiceService,
                paymentService,
                paymentRepository,
                systemLogPublisher,
                productStockService,
                requests
        );
    }

    private static Product product(Long id, String name, long price) {
        Product p = new Product();
        p.setId(id);
        p.setCode("PROD-" + id);
        p.setName(name);
        p.setPrice(price);
        return p;
    }

    private static ProductSerial serial(Long id, Long productId, String sn, ProductSerialStatus status) {
        return ProductSerial.builder()
                .id(id)
                .productId(productId)
                .serialNumber(sn)
                .status(status)
                .isTerminated(false)
                .build();
    }

    private void stubCommonWarrantyDeviceContext(
            Long warrantyId,
            Long oisId,
            Long productId,
            ProductSerial oldSerial,
            Order order,
            User customer
    ) {
        Warranty w = new Warranty();
        w.setId(warrantyId);
        w.setOrderItemSerialId(oisId);
        w.setStatus(true);
        w.setStartDate(Instant.now().minus(10, ChronoUnit.DAYS));
        w.setEndDate(Instant.now().plus(355, ChronoUnit.DAYS));

        OrderItemSerial ois = new OrderItemSerial();
        ois.setId(oisId);
        ois.setOrderItemId(300L);
        ois.setProductSerialId(oldSerial.getId());

        OrderItem oi = new OrderItem();
        oi.setId(300L);
        oi.setProductId(productId);
        oi.setOrder(order);

        Product prod = product(productId, "VGA RTX 4070", 15_000_000L);

        lenient().when(warranties.findById(warrantyId)).thenReturn(Optional.of(w));
        lenient().when(orderItemSerials.findById(oisId)).thenReturn(Optional.of(ois));
        lenient().when(orderItems.findById(300L)).thenReturn(Optional.of(oi));
        lenient().when(orders.findById(order.getId())).thenReturn(Optional.of(order));
        lenient().when(products.findById(productId)).thenReturn(Optional.of(prod));
        lenient().when(users.findById(customer.getId())).thenReturn(Optional.of(customer));
        lenient().when(productSerials.findById(oldSerial.getId())).thenReturn(Optional.of(oldSerial));
    }

    @Test
    @DisplayName("Case 1: Lỗi USER không được phép đổi mới 1:1 (cả luồng 2 bước và 1 bước)")
    void rejectExchange11WhenFaultTypeIsUser() {
        WarrantyRequest req = new WarrantyRequest();
        req.setId(1L);
        req.setRequestCode("WR-EX-01");
        req.setStatus(WarrantyRequestStatus.PENDING);
        when(requests.findById(1L)).thenReturn(Optional.of(req));

        TechnicalHandlingUpdateRequest technicalInput = new TechnicalHandlingUpdateRequest(
                2L, null, "Rơi vỡ do người dùng", "USER", "EXCHANGE_1_1",
                "Đổi mới", true, WarrantyRequestStatus.IN_PROGRESS
        );
        assertThrows(BadRequestException.class,
                () -> adminWarrantyService.updateTechnicalHandling(1L, technicalInput));

        when(requests.findByIdForUpdate(1L)).thenReturn(Optional.of(req));
        WarrantyExchangeRequest oneStepInput = new WarrantyExchangeRequest(
                2L, "USER_DAMAGE", "SN-NEW-01", null, "Lỗi người dùng", "Đổi mới"
        );
        assertThrows(BadRequestException.class,
                () -> adminWarrantyService.exchangeOneToOne(1L, oneStepInput));
    }

    @Test
    @DisplayName("Case 2: Không cho COMPLETED đổi 1:1 nếu chưa gán serial thay thế, sai model hoặc sai trạng thái")
    void rejectCompletedOrInvalidReplacementForExchange11() {
        WarrantyRequest req = new WarrantyRequest();
        req.setId(2L);
        req.setRequestCode("WR-EX-02");
        req.setWarrantyId(100L);
        req.setCustomerId(50L);
        req.setStatus(WarrantyRequestStatus.IN_PROGRESS);
        req.setFaultType(WarrantyFaultType.MANUFACTURER);
        req.setResolutionType(WarrantyResolutionType.EXCHANGE_1_1);

        Order order = new Order();
        order.setId(400L);
        order.setCode("ORD-400");
        order.setUserId(50L);
        User customer = new User();
        customer.setId(50L);
        customer.setFullName("Khách A");

        ProductSerial oldSerial = serial(500L, 10L, "SN-OLD-02", ProductSerialStatus.SOLD);
        stubCommonWarrantyDeviceContext(100L, 200L, 10L, oldSerial, order, customer);

        when(requests.findByIdForUpdate(2L)).thenReturn(Optional.of(req));
        when(parts.findByWarrantyRequestId(2L)).thenReturn(List.of());

        // Chưa có linh kiện WARRANTY nào gán serial thay thế -> phải chặn COMPLETED
        assertThrows(BadRequestException.class, () -> adminWarrantyService.updateTechnicalHandling(
                2L,
                new TechnicalHandlingUpdateRequest(
                        2L, null, "Lỗi NSX", "MANUFACTURER", "EXCHANGE_1_1",
                        "Đổi mới 1:1", false, WarrantyRequestStatus.COMPLETED
                )
        ));

        // 1 bước: Serial khác model -> chặn
        ProductSerial wrongModelSerial = serial(502L, 999L, "SN-OTHER-MODEL", ProductSerialStatus.IN_STOCK);
        when(productSerials.findFirstBySerialNumberIgnoreCase("SN-OTHER-MODEL"))
                .thenReturn(Optional.of(wrongModelSerial));
        when(productSerials.lockByIds(anyCollection())).thenReturn(List.of(oldSerial, wrongModelSerial));
        WarrantyPart exchangePart = new WarrantyPart();
        exchangePart.setId(700L);
        exchangePart.setWarrantyRequestId(2L);
        exchangePart.setType(WarrantyPartType.WARRANTY);
        exchangePart.setProductId(10L);
        exchangePart.setQuantity(1);
        exchangePart.setUnitCost(0L);
        exchangePart.setStatus(WarrantyPartStatus.PENDING);
        when(parts.save(any(WarrantyPart.class))).thenReturn(exchangePart);

        assertThrows(BadRequestException.class, () -> adminWarrantyService.exchangeOneToOne(
                2L,
                new WarrantyExchangeRequest(2L, "MANUFACTURER", "SN-OTHER-MODEL", null, "Lỗi NSX", "Đổi mới")
        ));

        // 1 bước: Serial cùng model nhưng trạng thái SOLD -> chặn
        ProductSerial alreadySoldSerial = serial(503L, 10L, "SN-ALREADY-SOLD", ProductSerialStatus.SOLD);
        when(productSerials.findFirstBySerialNumberIgnoreCase("SN-ALREADY-SOLD"))
                .thenReturn(Optional.of(alreadySoldSerial));
        when(productSerials.lockByIds(anyCollection())).thenReturn(List.of(oldSerial, alreadySoldSerial));

        assertThrows(BadRequestException.class, () -> adminWarrantyService.exchangeOneToOne(
                2L,
                new WarrantyExchangeRequest(2L, "MANUFACTURER", "SN-ALREADY-SOLD", null, "Lỗi NSX", "Đổi mới")
        ));
    }

    @Test
    @DisplayName("Case 3: Đổi mới 1:1 luồng 2 bước và 1 bước -> serial cũ sang DEFECTIVE, serial mới sang SOLD, đồng bộ tồn kho & xuất hóa đơn 0đ")
    void completeTwoStepAndOneStepExchange11TransitionsSerialsAndSyncsStock() {
        // --- 3A. Luồng 2 bước: Kỹ thuật chọn EXCHANGE_1_1 (tạo part 0đ) -> Kho gán serial -> Kỹ thuật COMPLETED ---
        WarrantyRequest req2Step = new WarrantyRequest();
        req2Step.setId(10L);
        req2Step.setRequestCode("WR-2STEP");
        req2Step.setWarrantyId(101L);
        req2Step.setCustomerId(51L);
        req2Step.setStatus(WarrantyRequestStatus.PENDING);

        Order order = new Order();
        order.setId(401L);
        order.setCode("ORD-401");
        order.setUserId(51L);
        User customer = new User();
        customer.setId(51L);
        customer.setFullName("Nguyễn Văn B");

        ProductSerial oldSerial = serial(510L, 10L, "SN-OLD-2STEP", ProductSerialStatus.SOLD);
        ProductSerial newSerial = serial(511L, 10L, "SN-NEW-2STEP", ProductSerialStatus.IN_STOCK);
        stubCommonWarrantyDeviceContext(101L, 201L, 10L, oldSerial, order, customer);
        when(productSerials.findById(511L)).thenReturn(Optional.of(newSerial));
        when(productSerials.findFirstBySerialNumberAndIsTerminatedFalse("SN-NEW-2STEP"))
                .thenReturn(Optional.of(newSerial));
        when(productSerials.save(any(ProductSerial.class))).thenAnswer(inv -> inv.getArgument(0));

        List<WarrantyPart> storedParts = new ArrayList<>();
        List<WarrantyPartSerial> storedLinks = new ArrayList<>();

        when(requests.findById(10L)).thenReturn(Optional.of(req2Step));
        when(requests.findByIdForUpdate(10L)).thenReturn(Optional.of(req2Step));
        when(requests.save(any(WarrantyRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(parts.findByWarrantyRequestId(10L)).thenAnswer(inv -> new ArrayList<>(storedParts));
        when(parts.findById(710L)).thenAnswer(inv -> storedParts.stream().findFirst());
        when(parts.save(any(WarrantyPart.class))).thenAnswer(inv -> {
            WarrantyPart p = inv.getArgument(0);
            if (p.getId() == null) {
                p.setId(710L);
                storedParts.add(p);
            }
            return p;
        });
        when(partSerials.save(any(WarrantyPartSerial.class))).thenAnswer(inv -> {
            WarrantyPartSerial link = inv.getArgument(0);
            storedLinks.add(link);
            return link;
        });
        when(partSerials.findByWarrantyPartId(710L)).thenAnswer(inv -> new ArrayList<>(storedLinks));
        when(productSerials.lockByIds(anyCollection())).thenAnswer(inv -> {
            Collection<Long> ids = inv.getArgument(0);
            List<ProductSerial> res = new ArrayList<>();
            if (ids.contains(oldSerial.getId())) res.add(oldSerial);
            if (ids.contains(newSerial.getId())) res.add(newSerial);
            return res;
        });
        final Invoice[] savedInvoice = new Invoice[1];
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> {
            Invoice i = inv.getArgument(0);
            i.setId(901L);
            savedInvoice[0] = i;
            return i;
        });
        when(invoiceRepository.findFirstByWarrantyRequestIdOrderByCreatedDateDesc(10L))
                .thenAnswer(inv -> Optional.ofNullable(savedInvoice[0]));

        // Bước 1: Kỹ thuật chuyển IN_PROGRESS + EXCHANGE_1_1 + autoCreateExchangePart=true
        adminWarrantyService.updateTechnicalHandling(
                10L,
                new TechnicalHandlingUpdateRequest(
                        2L, null, "Lỗi chip nhớ NSX", "MANUFACTURER", "EXCHANGE_1_1",
                        "Đổi mới 1:1", true, WarrantyRequestStatus.IN_PROGRESS
                )
        );
        assertEquals(1, storedParts.size());
        assertEquals(WarrantyPartType.WARRANTY, storedParts.get(0).getType());
        assertEquals(0L, storedParts.get(0).getUnitCost());

        // Bước 2: Thủ kho gán serial xuất kho -> USING_BY_TECHNICAL
        adminWarrantyService.assignSerialsToPart(
                10L, 710L, new WarrantyPartAssignSerialsRequest(List.of("SN-NEW-2STEP"), null)
        );
        assertEquals(ProductSerialStatus.USING_BY_TECHNICAL, newSerial.getStatus());
        assertEquals(WarrantyPartStatus.RESERVED, storedParts.get(0).getStatus());
        verify(productStockService, atLeastOnce()).syncProductStockStatus(argThat(c -> c.contains(10L)));

        // Bước 3: Kỹ thuật COMPLETED -> oldSerial DEFECTIVE, newSerial SOLD, xuất hóa đơn 0đ
        AdminWarrantyRequestResponse completed2Step = adminWarrantyService.updateTechnicalHandling(
                10L,
                new TechnicalHandlingUpdateRequest(
                        2L, null, "Lỗi chip nhớ NSX", "MANUFACTURER", "EXCHANGE_1_1",
                        "Đã đổi máy mới cho khách", false, WarrantyRequestStatus.COMPLETED
                )
        );

        assertEquals(WarrantyRequestStatus.COMPLETED, completed2Step.status());
        assertEquals("EXCHANGE_1_1", completed2Step.resolutionType());
        assertEquals(ProductSerialStatus.DEFECTIVE, oldSerial.getStatus());
        assertFalse(oldSerial.isTerminated());
        assertEquals(ProductSerialStatus.SOLD, newSerial.getStatus());
        assertEquals(WarrantyPartStatus.INSTALLED, storedParts.get(0).getStatus());
        assertEquals("SN-OLD-2STEP", completed2Step.defectiveSerialNumber());
        assertEquals("SN-NEW-2STEP", completed2Step.replacementSerialNumber());
        assertNotNull(completed2Step.exchangedAt());
        assertEquals(0L, completed2Step.totalCost());
        assertEquals(901L, completed2Step.invoiceId());

        // --- 3B. Luồng 1 bước tại quầy (exchangeOneToOne) ---
        WarrantyRequest req1Step = new WarrantyRequest();
        req1Step.setId(11L);
        req1Step.setRequestCode("WR-1STEP");
        req1Step.setWarrantyId(102L);
        req1Step.setCustomerId(51L);
        req1Step.setStatus(WarrantyRequestStatus.PENDING);

        ProductSerial oldOneStep = serial(520L, 10L, "SN-OLD-1STEP", ProductSerialStatus.SOLD);
        ProductSerial newOneStep = serial(521L, 10L, "SN-NEW-1STEP", ProductSerialStatus.IN_STOCK);
        Warranty w1 = new Warranty();
        w1.setId(102L);
        w1.setOrderItemSerialId(202L);
        w1.setStatus(true);
        OrderItemSerial ois1 = new OrderItemSerial();
        ois1.setId(202L);
        ois1.setOrderItemId(300L);
        ois1.setProductSerialId(oldOneStep.getId());

        when(warranties.findById(102L)).thenReturn(Optional.of(w1));
        when(orderItemSerials.findById(202L)).thenReturn(Optional.of(ois1));
        when(productSerials.findById(520L)).thenReturn(Optional.of(oldOneStep));
        when(productSerials.findById(521L)).thenReturn(Optional.of(newOneStep));
        when(productSerials.findFirstBySerialNumberIgnoreCase("SN-NEW-1STEP")).thenReturn(Optional.of(newOneStep));
        when(requests.findByIdForUpdate(11L)).thenReturn(Optional.of(req1Step));

        List<WarrantyPart> oneStepParts = new ArrayList<>();
        List<WarrantyPartSerial> oneStepLinks = new ArrayList<>();
        when(parts.findByWarrantyRequestId(11L)).thenAnswer(inv -> new ArrayList<>(oneStepParts));
        when(parts.save(any(WarrantyPart.class))).thenAnswer(inv -> {
            WarrantyPart p = inv.getArgument(0);
            if (p.getId() == null) {
                p.setId(720L);
                oneStepParts.add(p);
            }
            return p;
        });
        when(partSerials.findByWarrantyPartId(720L)).thenReturn(List.of());
        when(partSerials.save(any(WarrantyPartSerial.class))).thenAnswer(inv -> {
            WarrantyPartSerial link = inv.getArgument(0);
            oneStepLinks.add(link);
            return link;
        });
        when(productSerials.lockByIds(anyCollection())).thenReturn(List.of(oldOneStep, newOneStep));

        AdminWarrantyRequestResponse res1Step = adminWarrantyService.exchangeOneToOne(
                11L,
                new WarrantyExchangeRequest(2L, "MANUFACTURER", "SN-NEW-1STEP", null, "Lỗi nguồn NSX", "Đổi ngay tại quầy")
        );

        assertEquals(WarrantyRequestStatus.COMPLETED, res1Step.status());
        assertEquals(ProductSerialStatus.DEFECTIVE, oldOneStep.getStatus());
        assertEquals(ProductSerialStatus.SOLD, newOneStep.getStatus());
        assertEquals("SN-OLD-1STEP", res1Step.defectiveSerialNumber());
        assertEquals("SN-NEW-1STEP", res1Step.replacementSerialNumber());
        verify(productStockService, atLeast(2)).syncProductStockStatus(argThat(c -> c.contains(10L)));
    }

    @Test
    @DisplayName("Case 4: Từ chối (REJECTED) phiếu EXCHANGE_1_1 đang giữ serial kho -> giải phóng serial về IN_STOCK và đồng bộ tồn kho")
    void rejectExchange11ReleasesReservedSerialBackToInStock() {
        WarrantyRequest req = new WarrantyRequest();
        req.setId(20L);
        req.setRequestCode("WR-EX-REJ");
        req.setWarrantyId(105L);
        req.setCustomerId(52L);
        req.setStatus(WarrantyRequestStatus.IN_PROGRESS);
        req.setFaultType(WarrantyFaultType.MANUFACTURER);
        req.setResolutionType(WarrantyResolutionType.EXCHANGE_1_1);

        WarrantyPart reservedPart = new WarrantyPart();
        reservedPart.setId(750L);
        reservedPart.setWarrantyRequestId(20L);
        reservedPart.setType(WarrantyPartType.WARRANTY);
        reservedPart.setProductId(10L);
        reservedPart.setQuantity(1);
        reservedPart.setUnitCost(0L);
        reservedPart.setStatus(WarrantyPartStatus.RESERVED);

        WarrantyPartSerial link = new WarrantyPartSerial();
        link.setWarrantyPartId(750L);
        link.setProductSerialId(550L);

        ProductSerial oldSerial = serial(549L, 10L, "SN-OLD-REJ", ProductSerialStatus.SOLD);
        ProductSerial reservedSerial = serial(550L, 10L, "SN-RES-REJ", ProductSerialStatus.USING_BY_TECHNICAL);

        when(requests.findById(20L)).thenReturn(Optional.of(req));
        when(requests.save(any(WarrantyRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(parts.findByWarrantyRequestId(20L)).thenReturn(List.of(reservedPart));
        when(parts.save(any(WarrantyPart.class))).thenAnswer(inv -> inv.getArgument(0));
        when(partSerials.findByWarrantyPartIdIn(List.of(750L))).thenReturn(List.of(link));
        when(productSerials.findById(550L)).thenReturn(Optional.of(reservedSerial));
        when(productSerials.save(any(ProductSerial.class))).thenAnswer(inv -> inv.getArgument(0));

        AdminWarrantyRequestResponse rejectedRes = adminWarrantyService.updateTechnicalHandling(
                20L,
                new TechnicalHandlingUpdateRequest(
                        2L, null, "Phát hiện lỗi vào nước khi kiểm tra lại", "USER", "REPAIR",
                        "Từ chối đổi mới", false, WarrantyRequestStatus.REJECTED
                )
        );

        assertEquals(WarrantyRequestStatus.REJECTED, rejectedRes.status());
        assertEquals(ProductSerialStatus.IN_STOCK, reservedSerial.getStatus());
        assertEquals(ProductSerialStatus.SOLD, oldSerial.getStatus());
        assertEquals(WarrantyPartStatus.CANCELLED, reservedPart.getStatus());
        verify(productStockService, atLeastOnce()).syncProductStockStatus(argThat(c -> c.contains(10L)));
    }

    @Test
    @DisplayName("Case 5: Tra cứu serial cũ hiển thị retiredByExchange + currentActiveSerialNumber và chặn tạo phiếu trùng trên serial đã thu hồi")
    void lookupOldSerialShowsRetiredAndBlocksDuplicateWarrantyRequest() {
        Order order = new Order();
        order.setId(405L);
        order.setCode("ORD-405");
        order.setUserId(53L);
        User customer = new User();
        customer.setId(53L);
        customer.setFullName("Khách C");

        ProductSerial oldSerial = serial(600L, 10L, "SN-OLD-HIST", ProductSerialStatus.DEFECTIVE);
        ProductSerial activeNewSerial = serial(601L, 10L, "SN-NEW-CURR", ProductSerialStatus.SOLD);

        stubCommonWarrantyDeviceContext(110L, 210L, 10L, oldSerial, order, customer);
        when(productSerials.findById(601L)).thenReturn(Optional.of(activeNewSerial));

        Warranty w = warranties.findById(110L).orElseThrow();
        WarrantyRequest completedExchange = new WarrantyRequest();
        completedExchange.setId(30L);
        completedExchange.setRequestCode("WR-EX-DONE");
        completedExchange.setWarrantyId(110L);
        completedExchange.setCustomerId(53L);
        completedExchange.setStatus(WarrantyRequestStatus.COMPLETED);
        completedExchange.setFaultType(WarrantyFaultType.MANUFACTURER);
        completedExchange.setResolutionType(WarrantyResolutionType.EXCHANGE_1_1);
        completedExchange.setDefectiveSerialId(600L);
        completedExchange.setReplacementSerialId(601L);
        completedExchange.setExchangedAt(Instant.now().minus(1, ChronoUnit.DAYS));
        completedExchange.setCompletedAt(Instant.now().minus(1, ChronoUnit.DAYS));

        when(warranties.findBySerialNumber("SN-OLD-HIST")).thenReturn(List.of(w));
        when(requests.existsByDefectiveSerialIdAndStatus(600L, WarrantyRequestStatus.COMPLETED)).thenReturn(true);
        when(requests.findCompletedExchangesByOrderItemSerialId(210L)).thenReturn(List.of(completedExchange));
        when(requests.findByWarrantyIdInOrderByCreatedDateAsc(List.of(110L))).thenReturn(List.of(completedExchange));

        CustomerWarrantyLookupResponse lookup = customerWarrantyService.lookupBySerialNumber("SN-OLD-HIST");

        assertTrue(lookup.retiredByExchange());
        assertEquals("SN-NEW-CURR", lookup.currentActiveSerialNumber());
        assertTrue(lookup.timeline().stream().anyMatch(e -> e.id().startsWith("evt-exch-") && e.description().contains("SN-NEW-CURR")));

        // Chặn tạo phiếu mới nếu serial đang hoạt động không ở trạng thái SOLD (ví dụ khi chưa thay thế hoặc SN mới cũng đã DEFECTIVE)
        OrderItemSerial ois = orderItemSerials.findById(210L).orElseThrow();
        when(orderItemSerials.lockForWarranty(110L)).thenReturn(Optional.of(ois));
        when(requests.findCompletedExchangesByOrderItemSerialId(210L)).thenReturn(List.of());

        WarrantyRequestCreateRequest createInput = new WarrantyRequestCreateRequest(
                110L, 53L, "Báo lỗi lại trên serial đã chuyển DEFECTIVE", List.of()
        );
        assertThrows(BadRequestException.class, () -> warrantyRequestService.create(createInput));
    }

    @Test
    @DisplayName("Case 6: Hoàn trả NCC (PurchaseReturnService) nhận serial DEFECTIVE sau thu hồi bảo hành 1:1 và chuyển sang PENDING_RETURN")
    void purchaseReturnAcceptsRetiredDefectiveSerialFromWarrantyExchange() {
        PurchaseOrder po = new PurchaseOrder();
        po.setId(800L);
        po.setSupplierId(90L);

        GoodsReceipt gr = new GoodsReceipt();
        gr.setId(801L);
        gr.setCode("GR-801");
        gr.setPurchaseOrderId(800L);
        gr.setReceivedAt(Instant.now().minus(30, ChronoUnit.DAYS));

        ReceiptItem receiptItem = new ReceiptItem();
        receiptItem.setId(802L);
        receiptItem.setGoodsReceipt(gr);
        receiptItem.setActualUnitCost(12_000_000L);

        ProductSerial retiredDefective = ProductSerial.builder()
                .id(610L)
                .productId(10L)
                .serialNumber("SN-OLD-RET")
                .status(ProductSerialStatus.DEFECTIVE)
                .isTerminated(false)
                .receiptItem(receiptItem)
                .build();

        Supplier sup = new Supplier();
        sup.setId(90L);
        sup.setCode("SUP-90");
        sup.setName("Nhà phân phối ABC");

        when(purchaseReturnRepository.countByCode("PR-WARR-01", null)).thenReturn(0L);
        when(supplierRepository.findById(90L)).thenReturn(Optional.of(sup));
        when(purchaseReturnRepository.findActiveSerialsWithReceiptBySerialNumber("SN-OLD-RET"))
                .thenReturn(List.of(retiredDefective));
        when(purchaseReturnItemRepository.findSerialIdsInActiveReturns(anyList(), anyList(), isNull()))
                .thenReturn(java.util.Set.of());
        when(purchaseOrderRepository.findAllById(anyCollection())).thenReturn(List.of(po));
        when(purchaseReturnRepository.saveAndFlush(any(PurchaseReturn.class))).thenAnswer(inv -> {
            PurchaseReturn pr = inv.getArgument(0);
            pr.setId(950L);
            return pr;
        });
        when(products.findAllById(anyCollection())).thenReturn(List.of(product(10L, "VGA RTX 4070", 15_000_000L)));
        when(purchaseReturnMapper.toResponse(any(PurchaseReturn.class))).thenAnswer(inv -> {
            PurchaseReturn pr = inv.getArgument(0);
            return PurchaseReturnResponse.builder()
                    .id(pr.getId())
                    .code(pr.getCode())
                    .supplierId(pr.getSupplierId())
                    .status(pr.getStatus())
                    .totalAmount(pr.getTotalAmount())
                    .build();
        });
        when(purchaseReturnMapper.toItemResponse(any(PurchaseReturnItem.class))).thenAnswer(inv -> {
            PurchaseReturnItem item = inv.getArgument(0);
            return PurchaseReturnItemResponse.builder()
                    .productSerialId(item.getProductSerial().getId())
                    .serialNumber(item.getProductSerial().getSerialNumber())
                    .unitCost(item.getUnitCost())
                    .build();
        });

        PurchaseReturnCreateRequest req = PurchaseReturnCreateRequest.builder()
                .code("PR-WARR-01")
                .name("Xuất trả NCC serial bảo hành 1:1")
                .supplierId(90L)
                .reason("Lỗi NSX đã đổi mới 1:1 cho khách")
                .serialNumbers(List.of("SN-OLD-RET"))
                .build();

        PurchaseReturnResponse res = purchaseReturnService.createReturn(req);

        assertEquals("PR-WARR-01", res.getCode());
        assertEquals(12_000_000L, res.getTotalAmount());
        assertEquals(ProductSerialStatus.PENDING_RETURN, retiredDefective.getStatus());
        assertFalse(retiredDefective.isTerminated());
    }

    @Test
    @DisplayName("Case 7: Guard liên module chặn khôi phục thủ công DEFECTIVE->IN_STOCK và chặn RETURNED đơn hàng đã phát sinh bảo hành")
    void crossModuleGuardsBlockManualRestoreAndOrderReturn() {
        // 7A. ProductSerialService: chặn chuyển DEFECTIVE -> IN_STOCK / GOOD_CONDITION nếu từng bán hoặc thu hồi bảo hành
        ProductSerial retiredSerial = serial(620L, 10L, "SN-RET-GUARD", ProductSerialStatus.DEFECTIVE);
        when(productSerials.findById(620L)).thenReturn(Optional.of(retiredSerial));
        when(orderItemSerials.existsByProductSerialId(620L)).thenReturn(true);

        assertThrows(BadRequestException.class,
                () -> productSerialService.updateStatus(620L, ProductSerialStatus.IN_STOCK));
        assertThrows(BadRequestException.class,
                () -> productSerialService.updateStatus(620L, ProductSerialStatus.GOOD_CONDITION));

        when(orderItemSerials.existsByProductSerialId(620L)).thenReturn(false);
        when(requests.existsByDefectiveSerialId(620L)).thenReturn(true);
        assertThrows(BadRequestException.class,
                () -> productSerialService.updateStatus(620L, ProductSerialStatus.IN_STOCK));

        // 7B. OrderService: chặn COMPLETED -> RETURNED nếu đơn đã có phiếu bảo hành PENDING/IN_PROGRESS/COMPLETED
        Order completedOrder = new Order();
        completedOrder.setId(990L);
        completedOrder.setCode("ORD-990");
        completedOrder.setUserId(55L);
        completedOrder.setType(OrderType.IN_STORE);
        completedOrder.setStatus(OrderStatus.COMPLETED);

        when(orders.findForUpdate(990L)).thenReturn(Optional.of(completedOrder));
        when(requests.existsByOrderIdAndStatusIn(
                eq(990L),
                argThat(list -> list.containsAll(List.of(
                        WarrantyRequestStatus.PENDING,
                        WarrantyRequestStatus.IN_PROGRESS,
                        WarrantyRequestStatus.COMPLETED
                )))
        )).thenReturn(true);

        assertThrows(BadRequestException.class,
                () -> orderService.updateStatus(990L, OrderStatus.RETURNED, 1L, true));
        verify(orderSerialService, never()).releaseIncludingSold(anyLong());
    }

    @Test
    @DisplayName("Case 8: Serial lỗi đổi 1:1 hoàn trả NCC (RETURNED + isTerminated) -> inactive cho serial cũ, serial kế thừa vẫn ACTIVE và tạo phiếu bảo hành bình thường")
    void returnedTerminatedOldSerialIsInactiveWhileInheritedSerialRemainsActiveAndClaimable() {
        Order order = new Order();
        order.setId(410L);
        order.setCode("ORD-410");
        order.setUserId(60L);
        User customer = new User();
        customer.setId(60L);
        customer.setFullName("Khách D");

        ProductSerial oldSerial = serial(700L, 10L, "SN-OLD-TERM", ProductSerialStatus.RETURNING);
        ProductSerial inheritedSerial = serial(701L, 10L, "SN-NEW-INHERIT", ProductSerialStatus.SOLD);

        stubCommonWarrantyDeviceContext(120L, 220L, 10L, oldSerial, order, customer);
        Warranty w = warranties.findById(120L).orElseThrow();
        OrderItemSerial ois = orderItemSerials.findById(220L).orElseThrow();

        WarrantyRequest completedExchange = new WarrantyRequest();
        completedExchange.setId(40L);
        completedExchange.setRequestCode("WR-EX-700");
        completedExchange.setWarrantyId(120L);
        completedExchange.setCustomerId(60L);
        completedExchange.setStatus(WarrantyRequestStatus.COMPLETED);
        completedExchange.setFaultType(WarrantyFaultType.MANUFACTURER);
        completedExchange.setResolutionType(WarrantyResolutionType.EXCHANGE_1_1);
        completedExchange.setDefectiveSerialId(700L);
        completedExchange.setReplacementSerialId(701L);
        completedExchange.setExchangedAt(Instant.now().minus(2, ChronoUnit.DAYS));
        completedExchange.setCompletedAt(Instant.now().minus(2, ChronoUnit.DAYS));

        WarrantyPart installedPart = new WarrantyPart();
        installedPart.setId(790L);
        installedPart.setWarrantyRequestId(40L);
        installedPart.setType(WarrantyPartType.WARRANTY);
        installedPart.setProductId(10L);
        installedPart.setQuantity(1);
        installedPart.setStatus(WarrantyPartStatus.INSTALLED);

        WarrantyPartSerial replacementLink = new WarrantyPartSerial();
        replacementLink.setWarrantyPartId(790L);
        replacementLink.setProductSerialId(701L);

        // 1. Hoàn trả NCC giao thành công -> oldSerial chuyển RETURNED & isTerminated = true
        PurchaseReturn pr = PurchaseReturn.builder()
                .id(980L)
                .code("PR-TERM-01")
                .supplierId(90L)
                .status(PurchaseReturnStatus.DELIVERING)
                .items(List.of(PurchaseReturnItem.builder().productSerial(oldSerial).unitCost(10_000_000L).build()))
                .build();
        when(purchaseReturnRepository.findForUpdate(980L)).thenReturn(Optional.of(pr));
        when(orderItemSerials.findAllByProductSerialId(700L)).thenReturn(List.of(ois));
        when(requests.findByReplacementSerialIdAndStatus(700L, WarrantyRequestStatus.COMPLETED)).thenReturn(List.of());
        when(requests.findCompletedExchangesByOrderItemSerialId(220L)).thenReturn(List.of(completedExchange));
        when(productSerials.findById(701L)).thenReturn(Optional.of(inheritedSerial));

        purchaseReturnDeliveryHandler.onTerminalStatus(980L, DeliveryStatus.DELIVERED);

        assertEquals(ProductSerialStatus.RETURNED, oldSerial.getStatus());
        assertTrue(oldSerial.isTerminated());
        // Warranty gốc trong DB vẫn giữ status = true vì SN-NEW-INHERIT đang kế thừa
        assertTrue(w.isStatus());
        verify(warranties, never()).save(argThat(saved -> !saved.isStatus()));

        // 2. Tra cứu public & admin trên serial cũ (đã trả NCC + terminated) -> VOIDED / inactive
        when(warranties.findBySerialNumber("SN-OLD-TERM")).thenReturn(List.of(w));
        when(productSerials.findFirstBySerialNumberIgnoreCase("SN-OLD-TERM")).thenReturn(Optional.of(oldSerial));
        when(requests.existsByDefectiveSerialIdAndStatus(700L, WarrantyRequestStatus.COMPLETED)).thenReturn(true);
        when(requests.findByWarrantyIdInOrderByCreatedDateAsc(List.of(120L))).thenReturn(List.of(completedExchange));

        CustomerWarrantyLookupResponse oldPublicLookup = customerWarrantyService.lookupBySerialNumber("SN-OLD-TERM");
        assertFalse(oldPublicLookup.active());
        assertEquals("VOIDED", oldPublicLookup.status());
        assertEquals(0L, oldPublicLookup.remainingDays());
        assertTrue(oldPublicLookup.retiredByExchange());
        assertEquals("SN-NEW-INHERIT", oldPublicLookup.currentActiveSerialNumber());

        AdminWarrantyResponse oldAdminLookup = adminWarrantyService.getWarrantyBySerial("SN-OLD-TERM");
        assertFalse(oldAdminLookup.active());
        assertEquals("VOIDED", oldAdminLookup.status());
        assertEquals(0L, oldAdminLookup.remainingDays());

        // 3. Tra cứu public & admin trên serial kế thừa (SN-NEW-INHERIT) -> vẫn ACTIVE bình thường
        when(warranties.findBySerialNumber("SN-NEW-INHERIT")).thenReturn(List.of());
        when(partSerials.findByReplacementSerialNumber("SN-NEW-INHERIT", WarrantyPartStatus.INSTALLED))
                .thenReturn(List.of(replacementLink));
        when(parts.findById(790L)).thenReturn(Optional.of(installedPart));
        when(requests.findById(40L)).thenReturn(Optional.of(completedExchange));
        when(warranties.findByOrderItemSerialId(220L)).thenReturn(List.of(w));
        when(productSerials.findFirstBySerialNumberIgnoreCase("SN-NEW-INHERIT")).thenReturn(Optional.of(inheritedSerial));
        when(requests.existsByDefectiveSerialIdAndStatus(701L, WarrantyRequestStatus.COMPLETED)).thenReturn(false);

        CustomerWarrantyLookupResponse newPublicLookup = customerWarrantyService.lookupBySerialNumber("SN-NEW-INHERIT");
        assertTrue(newPublicLookup.active());
        assertEquals("ACTIVE", newPublicLookup.status());
        assertTrue(newPublicLookup.remainingDays() > 0);
        assertTrue(newPublicLookup.replacementSerial());
        assertFalse(newPublicLookup.retiredByExchange());

        AdminWarrantyResponse newAdminLookup = adminWarrantyService.getWarrantyBySerial("SN-NEW-INHERIT");
        assertTrue(newAdminLookup.active());
        assertEquals("ACTIVE", newAdminLookup.status());
        assertTrue(newAdminLookup.remainingDays() > 0);
        assertEquals("SN-NEW-INHERIT", newAdminLookup.serialNumber());

        // 4. Tạo phiếu bảo hành mới cho serial kế thừa SN-NEW-INHERIT -> thành công bình thường
        when(orderItemSerials.lockForWarranty(120L)).thenReturn(Optional.of(ois));
        when(requests.existsForSerial(eq(220L), anyList())).thenReturn(false);
        when(users.existsById(60L)).thenReturn(true);
        when(requests.save(any(WarrantyRequest.class))).thenAnswer(inv -> {
            WarrantyRequest r = inv.getArgument(0);
            if (r.getId() == null) r.setId(41L);
            return r;
        });

        var newReq = warrantyRequestService.create(
                new WarrantyRequestCreateRequest(120L, 60L, "Quạt kêu nhẹ trên máy mới đổi", List.of())
        );
        assertNotNull(newReq);
        assertEquals(WarrantyRequestStatus.PENDING, newReq.status());
    }

    @Test
    @DisplayName("Case 9: Serial hoàn trả NCC (RETURNED + isTerminated) và không còn serial kế thừa active -> chuyển Warranty.status = false (inactive)")
    void returnedTerminatedSerialWithoutActiveReplacementDeactivatesWarrantyInDb() {
        ProductSerial returnedSerial = serial(710L, 10L, "SN-NO-REPLACE", ProductSerialStatus.RETURNING);
        OrderItemSerial ois = new OrderItemSerial();
        ois.setId(230L);
        ois.setProductSerialId(710L);

        Warranty w = new Warranty();
        w.setId(130L);
        w.setOrderItemSerialId(230L);
        w.setStatus(true);
        w.setStartDate(Instant.now().minus(5, ChronoUnit.DAYS));
        w.setEndDate(Instant.now().plus(360, ChronoUnit.DAYS));

        PurchaseReturn pr = PurchaseReturn.builder()
                .id(981L)
                .code("PR-TERM-02")
                .supplierId(90L)
                .status(PurchaseReturnStatus.DELIVERING)
                .items(List.of(PurchaseReturnItem.builder().productSerial(returnedSerial).unitCost(10_000_000L).build()))
                .build();

        when(purchaseReturnRepository.findForUpdate(981L)).thenReturn(Optional.of(pr));
        when(orderItemSerials.findAllByProductSerialId(710L)).thenReturn(List.of(ois));
        when(requests.findByReplacementSerialIdAndStatus(710L, WarrantyRequestStatus.COMPLETED)).thenReturn(List.of());
        when(requests.findCompletedExchangesByOrderItemSerialId(230L)).thenReturn(List.of());
        when(warranties.findByOrderItemSerialId(230L)).thenReturn(List.of(w));

        purchaseReturnDeliveryHandler.onTerminalStatus(981L, DeliveryStatus.DELIVERED);

        assertEquals(ProductSerialStatus.RETURNED, returnedSerial.getStatus());
        assertTrue(returnedSerial.isTerminated());
        assertFalse(w.isStatus());
        assertNotNull(w.getNote());
        assertTrue(w.getNote().contains("SN-NO-REPLACE"));
        verify(warranties).save(w);
    }
}
