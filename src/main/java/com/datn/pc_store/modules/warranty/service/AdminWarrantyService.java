package com.datn.pc_store.modules.warranty.service;

import com.datn.pc_store.common.dto.PageResponse;
import com.datn.pc_store.common.exception.BadRequestException;
import com.datn.pc_store.common.exception.ResourceNotFoundException;
import com.datn.pc_store.modules.brand.repository.BrandRepository;
import com.datn.pc_store.modules.category.entity.Category;
import com.datn.pc_store.modules.category.repository.CategoryRepository;
import com.datn.pc_store.modules.goodsreceipt.entity.ProductSerial;
import com.datn.pc_store.modules.goodsreceipt.enums.ProductSerialStatus;
import com.datn.pc_store.modules.goodsreceipt.repository.ProductSerialRepository;
import com.datn.pc_store.modules.order.entity.Invoice;
import com.datn.pc_store.modules.order.entity.Order;
import com.datn.pc_store.modules.order.entity.OrderItem;
import com.datn.pc_store.modules.order.entity.OrderItemSerial;
import com.datn.pc_store.modules.order.enums.InvoiceStatus;
import com.datn.pc_store.modules.order.enums.OrderStatus;
import com.datn.pc_store.modules.order.repository.InvoiceRepository;
import com.datn.pc_store.modules.order.repository.OrderItemRepository;
import com.datn.pc_store.modules.order.repository.OrderItemSerialRepository;
import com.datn.pc_store.modules.order.repository.OrderRepository;
import com.datn.pc_store.modules.order.service.InvoiceService;
import com.datn.pc_store.modules.product.entity.Product;
import com.datn.pc_store.modules.product.entity.ProductCategory;
import com.datn.pc_store.modules.product.repository.ProductCategoryRepository;
import com.datn.pc_store.modules.product.repository.ProductRepository;
import com.datn.pc_store.modules.product.service.ProductStockService;
import com.datn.pc_store.modules.systemlog.dto.SystemLogCreateCommand;
import com.datn.pc_store.modules.systemlog.enums.SystemLogAction;
import com.datn.pc_store.modules.systemlog.enums.SystemLogModule;
import com.datn.pc_store.modules.systemlog.event.SystemLogPublisher;
import com.datn.pc_store.modules.user.entity.User;
import com.datn.pc_store.modules.user.repository.UserRepository;
import com.datn.pc_store.modules.warranty.dto.*;
import com.datn.pc_store.modules.warranty.entity.*;
import com.datn.pc_store.modules.warranty.enums.WarrantyFaultType;
import com.datn.pc_store.modules.warranty.enums.WarrantyPartStatus;
import com.datn.pc_store.modules.warranty.enums.WarrantyPartType;
import com.datn.pc_store.modules.warranty.enums.WarrantyRequestStatus;
import com.datn.pc_store.modules.warranty.enums.WarrantyResolutionType;
import com.datn.pc_store.modules.warranty.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminWarrantyService {

    private final WarrantyRepository warranties;
    private final WarrantyPolicyRepository policies;
    private final WarrantyRequestRepository requests;
    private final WarrantyPartRepository parts;
    private final WarrantyPartSerialRepository partSerials;
    private final OrderItemSerialRepository orderItemSerials;
    private final OrderItemRepository orderItems;
    private final OrderRepository orders;
    private final ProductSerialRepository productSerials;
    private final ProductRepository products;
    private final BrandRepository brands;
    private final ProductCategoryRepository productCategories;
    private final CategoryRepository categories;
    private final UserRepository users;
    private final WarrantyRequestService warrantyRequestService;
    private final InvoiceService invoiceService;
    private final InvoiceRepository invoiceRepository;
    private final SystemLogPublisher systemLogPublisher;
    private final ProductStockService productStockService;

    // ==================== 1. PRODUCT WARRANTIES ====================

    public PageResponse<AdminWarrantyResponse> getAllWarranties(
            String keyword, String serialNumber, String orderCode, String status, Pageable pageable) {
        List<Warranty> all = warranties.findAll();
        Instant now = Instant.now();

        List<AdminWarrantyResponse> mapped = all.stream()
                .map(w -> buildWarrantyResponse(w, now))
                .filter(res -> {
                    if (serialNumber != null && !serialNumber.isBlank()) {
                        String snFilter = serialNumber.trim().toLowerCase();
                        boolean snMatch = (res.serialNumber() != null && res.serialNumber().toLowerCase().contains(snFilter))
                                || (res.currentActiveSerialNumber() != null && res.currentActiveSerialNumber().toLowerCase().contains(snFilter));
                        if (!snMatch) {
                            return false;
                        }
                    }
                    if (orderCode != null && !orderCode.isBlank()) {
                        if (res.orderCode() == null || !res.orderCode().toLowerCase().contains(orderCode.trim().toLowerCase())) {
                            return false;
                        }
                    }
                    if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
                        if (!status.equalsIgnoreCase(res.status())) {
                            return false;
                        }
                    }
                    if (keyword != null && !keyword.isBlank()) {
                        String kw = keyword.trim().toLowerCase();
                        boolean match = (res.serialNumber() != null && res.serialNumber().toLowerCase().contains(kw))
                                || (res.currentActiveSerialNumber() != null && res.currentActiveSerialNumber().toLowerCase().contains(kw))
                                || (res.productName() != null && res.productName().toLowerCase().contains(kw))
                                || (res.customerName() != null && res.customerName().toLowerCase().contains(kw))
                                || (res.customerPhone() != null && res.customerPhone().contains(kw))
                                || (res.orderCode() != null && res.orderCode().toLowerCase().contains(kw));
                        if (!match) return false;
                    }
                    return true;
                })
                .sorted((a, b) -> Long.compare(b.id(), a.id()))
                .collect(Collectors.toList());

        int totalElements = mapped.size();
        int page = pageable.getPageNumber();
        int size = pageable.getPageSize();
        int fromIndex = Math.min(page * size, totalElements);
        int toIndex = Math.min(fromIndex + size, totalElements);
        List<AdminWarrantyResponse> content = mapped.subList(fromIndex, toIndex);
        int totalPages = (int) Math.ceil((double) totalElements / size);

        return PageResponse.<AdminWarrantyResponse>builder()
                .content(content)
                .pageNumber(page)
                .pageSize(size)
                .totalElements(totalElements)
                .totalPages(totalPages)
                .first(page == 0)
                .last(page >= totalPages - 1)
                .empty(content.isEmpty())
                .build();
    }

    public AdminWarrantyResponse getWarrantyById(Long id) {
        Warranty w = warranties.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Bảo hành sản phẩm", "id", id));
        return buildWarrantyResponse(w, Instant.now());
    }

    public AdminWarrantyResponse getWarrantyBySerial(String serialNumber) {
        Instant now = Instant.now();
        String cleanSerial = serialNumber != null ? serialNumber.trim() : "";
        List<Warranty> list = resolveWarrantiesBySerial(cleanSerial);
        Warranty primary = selectPrimaryWarranty(list, now);
        ProductSerial queriedSerial = cleanSerial.isEmpty()
                ? null
                : productSerials.findFirstBySerialNumberIgnoreCase(cleanSerial).orElse(null);
        return buildWarrantyResponse(primary, now, queriedSerial);
    }

    @Transactional
    public AdminWarrantyResponse extendWarranty(Long id, WarrantyExtendRequest req) {
        Warranty w = warranties.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Bảo hành sản phẩm", "id", id));
        int days = req.additionalDays() != null ? req.additionalDays() : 0;
        w.setEndDate(w.getEndDate().plus(days, ChronoUnit.DAYS));
        if (req.note() != null && !req.note().isBlank()) {
            w.setNote(w.getNote() != null ? w.getNote() + "; " + req.note() : req.note());
        }
        if (w.getEndDate().isAfter(Instant.now())) {
            w.setStatus(true);
        }
        Warranty saved = warranties.save(w);
        AdminWarrantyResponse response = buildWarrantyResponse(saved, Instant.now());
        if (systemLogPublisher != null) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.WARRANTY)
                    .action(SystemLogAction.UPDATE)
                    .resourceType("WARRANTY")
                    .resourceId(saved.getId())
                    .resourceCode(response.serialNumber())
                    .description("Gia hạn bảo hành thêm " + days + " ngày cho thiết bị " + response.serialNumber())
                    .detailMap(Map.of("additionalDays", days, "newEndDate", saved.getEndDate().toString()))
                    .build());
        }
        return response;
    }

    @Transactional
    public AdminWarrantyResponse voidWarranty(Long id) {
        Warranty w = warranties.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Bảo hành sản phẩm", "id", id));
        w.setStatus(false);
        Warranty saved = warranties.save(w);
        AdminWarrantyResponse response = buildWarrantyResponse(saved, Instant.now());
        if (systemLogPublisher != null) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.WARRANTY)
                    .action(SystemLogAction.UPDATE_STATUS)
                    .resourceType("WARRANTY")
                    .resourceId(saved.getId())
                    .resourceCode(response.serialNumber())
                    .description("Hủy hiệu lực bảo hành cho thiết bị " + response.serialNumber())
                    .build());
        }
        return response;
    }

    // ==================== 2. WARRANTY REQUESTS & TECHNICAL ====================

    public PageResponse<AdminWarrantyRequestResponse> getAllRequests(
            String keyword, WarrantyRequestStatus status, Long technicianId, Pageable pageable) {
        List<WarrantyRequest> all = requests.findAll();

        List<AdminWarrantyRequestResponse> mapped = all.stream()
                .map(this::buildRequestResponse)
                .filter(res -> {
                    if (status != null && res.status() != status) {
                        return false;
                    }
                    if (technicianId != null && !Objects.equals(res.technicianId(), technicianId)) {
                        return false;
                    }
                    if (keyword != null && !keyword.isBlank()) {
                        String kw = keyword.trim().toLowerCase();
                        boolean match = (res.requestCode() != null && res.requestCode().toLowerCase().contains(kw))
                                || (res.invoiceCode() != null && res.invoiceCode().toLowerCase().contains(kw))
                                || (res.serialNumber() != null && res.serialNumber().toLowerCase().contains(kw))
                                || (res.customerName() != null && res.customerName().toLowerCase().contains(kw))
                                || (res.customerPhone() != null && res.customerPhone().contains(kw))
                                || (res.productName() != null && res.productName().toLowerCase().contains(kw));
                        if (!match) return false;
                    }
                    return true;
                })
                .sorted((a, b) -> Long.compare(b.id(), a.id()))
                .collect(Collectors.toList());

        int totalElements = mapped.size();
        int page = pageable.getPageNumber();
        int size = pageable.getPageSize();
        int fromIndex = Math.min(page * size, totalElements);
        int toIndex = Math.min(fromIndex + size, totalElements);
        List<AdminWarrantyRequestResponse> content = mapped.subList(fromIndex, toIndex);
        int totalPages = (int) Math.ceil((double) totalElements / size);

        return PageResponse.<AdminWarrantyRequestResponse>builder()
                .content(content)
                .pageNumber(page)
                .pageSize(size)
                .totalElements(totalElements)
                .totalPages(totalPages)
                .first(page == 0)
                .last(page >= totalPages - 1)
                .empty(content.isEmpty())
                .build();
    }

    public AdminWarrantyRequestResponse getRequestById(Long id) {
        WarrantyRequest req = requests.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Phiếu yêu cầu bảo hành", "id", id));
        return buildRequestResponse(req);
    }

    public AdminWarrantyRequestResponse getRequestByCode(String requestCode) {
        String cleanCode = requestCode != null ? requestCode.trim() : "";
        WarrantyRequest req = requests.findByRequestCode(cleanCode)
                .orElseThrow(() -> new ResourceNotFoundException("Phiếu yêu cầu bảo hành", "requestCode", requestCode));
        return buildRequestResponse(req);
    }

    @Transactional
    public AdminWarrantyRequestResponse createRequest(WarrantyRequestCreateRequest input) {
        WarrantyRequestResponse res = warrantyRequestService.create(input);
        WarrantyRequest created = requests.findById(res.id()).orElseThrow();
        return buildRequestResponse(created);
    }

    @Transactional
    public AdminWarrantyRequestResponse updateTechnicalHandling(Long requestId, TechnicalHandlingUpdateRequest input) {
        WarrantyRequest req = requests.findByIdForUpdate(requestId)
                .or(() -> requests.findById(requestId))
                .orElseThrow(() -> new ResourceNotFoundException("Phiếu bảo hành", "id", requestId));

        if (req.getStatus() == WarrantyRequestStatus.COMPLETED || req.getStatus() == WarrantyRequestStatus.REJECTED) {
            throw new BadRequestException("Phiếu bảo hành đã hoàn tất hoặc bị từ chối, không thể chỉnh sửa.");
        }

        if (input.technicianId() != null) {
            req.setTechnicianId(input.technicianId());
        }
        if (input.inspectionNotes() != null) {
            req.setInspectionNotes(input.inspectionNotes());
        }
        if (input.solution() != null) {
            req.setSolution(input.solution());
        }
        if (input.faultType() != null && !input.faultType().isBlank()) {
            req.setFaultType(WarrantyFaultType.fromJson(input.faultType()));
        }
        if (input.resolutionType() != null && !input.resolutionType().isBlank()) {
            req.setResolutionType(WarrantyResolutionType.fromJson(input.resolutionType()));
        }

        WarrantyResolutionType effectiveResolution = req.getResolutionType() != null
                ? req.getResolutionType()
                : WarrantyResolutionType.REPAIR;
        req.setResolutionType(effectiveResolution);

        boolean isRejecting = input.status() == WarrantyRequestStatus.REJECTED;
        if (!isRejecting && effectiveResolution == WarrantyResolutionType.EXCHANGE_1_1) {
            if (req.getFaultType() != WarrantyFaultType.MANUFACTURER) {
                throw new BadRequestException("Chỉ lỗi từ nhà cung cấp (MANUFACTURER) mới được phép áp dụng đổi mới 1:1.");
            }
            OriginDeviceContext originCtx = resolveOriginDeviceContext(req.getWarrantyId());
            if (originCtx.warranty() != null && !originCtx.warranty().isStatus()) {
                throw new BadRequestException("Gói bảo hành gốc đã bị thu hồi hoặc không còn hiệu lực.");
            }
            boolean shouldAutoCreate = input.autoCreateExchangePart() != null
                    ? input.autoCreateExchangePart()
                    : input.status() != WarrantyRequestStatus.COMPLETED;
            if (shouldAutoCreate && originCtx.productId() != null) {
                ensureExchangePartExists(req.getId(), originCtx.productId());
            }
        }

        List<WarrantyPart> completedParts = null;
        Invoice issuedInvoice = null;
        Instant now = Instant.now();

        if (input.status() != null) {
            if (input.status() == WarrantyRequestStatus.COMPLETED) {
                if (req.getFaultType() == null) {
                    throw new BadRequestException("Vui lòng xác định loại lỗi giám định trước khi hoàn tất phiếu bảo hành.");
                }
                List<WarrantyPart> reqParts = parts.findByWarrantyRequestId(requestId);
                if (effectiveResolution == WarrantyResolutionType.EXCHANGE_1_1) {
                    OriginDeviceContext originCtx = resolveOriginDeviceContext(req.getWarrantyId());
                    if (originCtx.productId() == null || originCtx.currentActiveSerialId() == null) {
                        throw new BadRequestException("Không xác định được thiết bị hoặc serial gốc để thực hiện đổi mới 1:1.");
                    }
                    WarrantyPart exchangePart = reqParts.stream()
                            .filter(p -> p.getStatus() != WarrantyPartStatus.CANCELLED
                                    && p.getStatus() != WarrantyPartStatus.RETURNED
                                    && p.getType() == WarrantyPartType.WARRANTY
                                    && Objects.equals(p.getProductId(), originCtx.productId())
                                    && p.getQuantity() == 1)
                            .findFirst()
                            .orElseThrow(() -> new BadRequestException(
                                    "Chưa có linh kiện đổi mới 1:1 hợp lệ được thủ kho gán serial cho sản phẩm này."));
                    if (exchangePart.getStatus() != WarrantyPartStatus.RESERVED) {
                        throw new BadRequestException("Linh kiện đổi mới 1:1 chưa được thủ kho gán đủ serial thay thế (RESERVED).");
                    }
                    List<WarrantyPartSerial> exchangeLinks = partSerials.findByWarrantyPartId(exchangePart.getId());
                    if (exchangeLinks.size() != 1) {
                        throw new BadRequestException("Linh kiện đổi mới 1:1 phải được gán đúng 1 serial thay thế.");
                    }
                    Long newSerialId = exchangeLinks.get(0).getProductSerialId();
                    return executeOneToOneExchange(
                            req, originCtx, exchangePart, newSerialId, reqParts, now, true
                    );
                }

                req.setStatus(WarrantyRequestStatus.COMPLETED);
                req.setCompletedAt(now);

                // Kiểm tra các linh kiện loại WARRANTY hoặc UPGRADE phải được gán đủ serial
                for (WarrantyPart p : reqParts) {
                    if ((p.getType() == WarrantyPartType.WARRANTY || p.getType() == WarrantyPartType.UPGRADE)
                            && p.getStatus() == WarrantyPartStatus.PENDING) {
                        throw new BadRequestException("Linh kiện ID " + p.getId() + " (" + p.getType()
                                + ") chưa được thủ kho gán đủ serial để hoàn tất đóng ca.");
                    }
                }

                for (WarrantyPart p : reqParts) {
                    if (p.getStatus() == WarrantyPartStatus.RESERVED || p.getStatus() == WarrantyPartStatus.PENDING) {
                        p.setStatus(WarrantyPartStatus.INSTALLED);
                        parts.save(p);
                    }
                }

                // Cập nhật trạng thái các serial liên quan sang SOLD (theo quyết định Q1)
                List<Long> partIds = reqParts.stream().map(WarrantyPart::getId).collect(Collectors.toList());
                if (!partIds.isEmpty()) {
                    List<WarrantyPartSerial> links = partSerials.findByWarrantyPartIdIn(partIds);
                    for (WarrantyPartSerial link : links) {
                        productSerials.findById(link.getProductSerialId()).ifPresent(ps -> {
                            ps.setStatus(ProductSerialStatus.SOLD);
                            productSerials.save(ps);
                        });
                    }
                }

                // Cập nhật tổng chi phí khách phải trả (loại trừ part đã hủy/trả)
                long totalCost = reqParts.stream()
                        .filter(p -> p.getStatus() != WarrantyPartStatus.CANCELLED
                                && p.getStatus() != WarrantyPartStatus.RETURNED)
                        .mapToLong(p -> p.getUnitCost() * p.getQuantity())
                        .sum();
                req.setTotalCost(totalCost);
                completedParts = reqParts;

            } else if (input.status() == WarrantyRequestStatus.REJECTED) {
                req.setStatus(WarrantyRequestStatus.REJECTED);
                // Rollback toàn bộ serial đã giữ về IN_STOCK, hủy liên kết và chuyển part sang CANCELLED (theo quyết định Q3)
                List<WarrantyPart> reqParts = parts.findByWarrantyRequestId(requestId);
                List<Long> partIds = reqParts.stream().map(WarrantyPart::getId).collect(Collectors.toList());
                Set<Long> releasedProductIds = new HashSet<>();
                if (!partIds.isEmpty()) {
                    List<WarrantyPartSerial> links = partSerials.findByWarrantyPartIdIn(partIds);
                    for (WarrantyPartSerial link : links) {
                        productSerials.findById(link.getProductSerialId()).ifPresent(ps -> {
                            if (ps.getStatus() == ProductSerialStatus.USING_BY_TECHNICAL) {
                                ps.setStatus(ProductSerialStatus.IN_STOCK);
                                productSerials.save(ps);
                                if (ps.getProductId() != null) {
                                    releasedProductIds.add(ps.getProductId());
                                }
                            }
                        });
                    }
                    partSerials.deleteByWarrantyPartIdIn(partIds);
                }

                for (WarrantyPart p : reqParts) {
                    p.setStatus(WarrantyPartStatus.CANCELLED);
                    parts.save(p);
                }
                req.setTotalCost(0L);
                if (invoiceService != null) {
                    invoiceService.cancelInvoiceForWarrantyRequest(requestId);
                }
                syncProductStockIfPresent(releasedProductIds);
            } else {
                req.setStatus(input.status());
            }
        }

        WarrantyRequest saved = requests.save(req);
        if (input.status() == WarrantyRequestStatus.COMPLETED && invoiceService != null) {
            // Tự động xuất hóa đơn (kể cả phiếu 0đ); KHÔNG kích hoạt bảo hành mới
            issuedInvoice = invoiceService.createInvoiceForCompletedWarrantyRequest(saved, completedParts);
        }

        if (systemLogPublisher != null) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.WARRANTY)
                    .action(input.status() != null ? SystemLogAction.UPDATE_STATUS : SystemLogAction.UPDATE)
                    .resourceType("WARRANTY_REQUEST")
                    .resourceId(saved.getId())
                    .resourceCode(saved.getRequestCode())
                    .description("Cập nhật xử lý kỹ thuật phiếu bảo hành " + saved.getRequestCode())
                    .detailMap(SystemLogPublisher.details(
                            "status", saved.getStatus().name(),
                            "faultType", saved.getFaultType() != null ? saved.getFaultType().name() : null,
                            "resolutionType", saved.getResolutionType() != null ? saved.getResolutionType().name() : null,
                            "invoiceCode", issuedInvoice != null ? issuedInvoice.getCode() : null
                    ))
                    .build());
        }
        return buildRequestResponse(saved);
    }

    @Transactional
    public AdminWarrantyRequestResponse exchangeOneToOne(Long requestId, WarrantyExchangeRequest input) {
        if (input == null) {
            throw new BadRequestException("Dữ liệu đổi mới 1:1 không được để trống.");
        }
        WarrantyRequest req = requests.findByIdForUpdate(requestId)
                .or(() -> requests.findById(requestId))
                .orElseThrow(() -> new ResourceNotFoundException("Phiếu bảo hành", "id", requestId));

        if (req.getStatus() != WarrantyRequestStatus.PENDING && req.getStatus() != WarrantyRequestStatus.IN_PROGRESS) {
            throw new BadRequestException("Chỉ có thể đổi mới 1:1 cho phiếu bảo hành đang ở trạng thái PENDING hoặc IN_PROGRESS.");
        }

        WarrantyFaultType parsedFault = WarrantyFaultType.fromJson(input.faultType());
        if (parsedFault == null) {
            parsedFault = req.getFaultType();
        }
        if (parsedFault != WarrantyFaultType.MANUFACTURER) {
            throw new BadRequestException("Chỉ lỗi từ nhà cung cấp (MANUFACTURER) mới được phép áp dụng đổi mới 1:1.");
        }

        if (input.technicianId() != null) {
            req.setTechnicianId(input.technicianId());
        }
        if (input.inspectionNotes() != null) {
            req.setInspectionNotes(input.inspectionNotes());
        }
        if (input.solution() != null && !input.solution().isBlank()) {
            req.setSolution(input.solution());
        } else if (req.getSolution() == null || req.getSolution().isBlank()) {
            req.setSolution("Đổi mới 1:1 nguyên sản phẩm cùng model cho khách hàng");
        }
        req.setFaultType(WarrantyFaultType.MANUFACTURER);
        req.setResolutionType(WarrantyResolutionType.EXCHANGE_1_1);

        OriginDeviceContext originCtx = resolveOriginDeviceContext(req.getWarrantyId());
        if (originCtx.warranty() == null || originCtx.productId() == null || originCtx.currentActiveSerialId() == null) {
            throw new BadRequestException("Không xác định được thiết bị và serial gốc từ gói bảo hành của phiếu.");
        }
        if (!originCtx.warranty().isStatus()) {
            throw new BadRequestException("Gói bảo hành gốc đã bị thu hồi hoặc không còn hiệu lực.");
        }

        ProductSerial newSerialCandidate = resolveExchangeReplacementSerial(input);
        if (Objects.equals(newSerialCandidate.getId(), originCtx.currentActiveSerialId())) {
            throw new BadRequestException("Serial thay thế mới không được trùng với serial hiện tại của thiết bị.");
        }

        List<WarrantyPart> reqParts = parts.findByWarrantyRequestId(requestId);
        WarrantyPart exchangePart = reqParts.stream()
                .filter(p -> p.getStatus() != WarrantyPartStatus.CANCELLED
                        && p.getStatus() != WarrantyPartStatus.RETURNED
                        && p.getType() == WarrantyPartType.WARRANTY
                        && Objects.equals(p.getProductId(), originCtx.productId())
                        && p.getQuantity() == 1)
                .findFirst()
                .orElse(null);

        if (exchangePart == null) {
            exchangePart = ensureExchangePartExists(req.getId(), originCtx.productId());
            reqParts = parts.findByWarrantyRequestId(requestId);
        }

        // Gỡ serial tạm khác nếu part trước đó đang giữ một serial khác serial được chọn
        List<WarrantyPartSerial> existingLinks = partSerials.findByWarrantyPartId(exchangePart.getId());
        boolean alreadyLinked = false;
        Set<Long> releasedProductIds = new HashSet<>();
        for (WarrantyPartSerial link : existingLinks) {
            if (Objects.equals(link.getProductSerialId(), newSerialCandidate.getId())) {
                alreadyLinked = true;
            } else {
                productSerials.findById(link.getProductSerialId()).ifPresent(ps -> {
                    if (ps.getStatus() == ProductSerialStatus.USING_BY_TECHNICAL) {
                        ps.setStatus(ProductSerialStatus.IN_STOCK);
                        productSerials.save(ps);
                        if (ps.getProductId() != null) {
                            releasedProductIds.add(ps.getProductId());
                        }
                    }
                });
                partSerials.delete(link);
            }
        }
        if (!alreadyLinked) {
            WarrantyPartSerial link = new WarrantyPartSerial();
            link.setWarrantyPartId(exchangePart.getId());
            link.setProductSerialId(newSerialCandidate.getId());
            partSerials.save(link);
        }
        if (!releasedProductIds.isEmpty()) {
            syncProductStockIfPresent(releasedProductIds);
        }

        return executeOneToOneExchange(
                req, originCtx, exchangePart, newSerialCandidate.getId(), reqParts, Instant.now(), false
        );
    }

    @Transactional
    public AdminWarrantyRequestResponse addPartToRequest(
            Long requestId,
            WarrantyPartType type,
            Long productId,
            Integer quantity,
            Integer warrantyCoveragePercent,
            Long unitCost
    ) {
        WarrantyRequest req = requests.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Phiếu bảo hành", "id", requestId));

        if (req.getStatus() == WarrantyRequestStatus.COMPLETED || req.getStatus() == WarrantyRequestStatus.REJECTED) {
            throw new BadRequestException("Không thể thêm linh kiện vào phiếu bảo hành đã hoàn tất hoặc bị từ chối.");
        }

        WarrantyPartType partType = type != null ? type : WarrantyPartType.WARRANTY;
        Product product = null;
        if (partType == WarrantyPartType.WARRANTY || partType == WarrantyPartType.UPGRADE) {
            if (productId == null) {
                throw new BadRequestException("Linh kiện loại " + partType + " bắt buộc phải chọn sản phẩm cụ thể.");
            }
            product = products.findById(productId)
                    .orElseThrow(() -> new ResourceNotFoundException("Sản phẩm linh kiện", "id", productId));
        } else if (productId != null) {
            product = products.findById(productId).orElse(null);
        }

        long originalPrice = product != null && product.getPrice() != null ? product.getPrice() : 0L;
        int coverage = 0;
        long finalUnitCost;

        if (partType == WarrantyPartType.WARRANTY) {
            coverage = warrantyCoveragePercent != null ? warrantyCoveragePercent : 100;
            if (coverage < 0 || coverage > 100) {
                throw new BadRequestException("Phần trăm bảo hành phải nằm trong khoảng 0 - 100%.");
            }
            long autoCost = Math.round(originalPrice * (1.0 - (coverage / 100.0)));
            finalUnitCost = unitCost != null ? unitCost : autoCost;
        } else if (partType == WarrantyPartType.UPGRADE) {
            finalUnitCost = unitCost != null ? unitCost : originalPrice;
        } else { // REPAIR
            finalUnitCost = unitCost != null ? unitCost : 0L;
        }

        int qty = quantity != null && quantity > 0 ? quantity : 1;

        WarrantyPart part = new WarrantyPart();
        part.setWarrantyRequestId(requestId);
        part.setType(partType);
        part.setProductId(productId);
        part.setQuantity(qty);
        part.setOriginalPrice(originalPrice);
        part.setWarrantyCoveragePercent(coverage);
        part.setUnitCost(finalUnitCost);
        part.setStatus(WarrantyPartStatus.PENDING);

        parts.save(part);

        // Cập nhật lại totalCost của phiếu (loại trừ part đã hủy/trả)
        List<WarrantyPart> allParts = parts.findByWarrantyRequestId(requestId);
        long grandTotal = allParts.stream()
                .filter(p -> p.getStatus() != WarrantyPartStatus.CANCELLED
                        && p.getStatus() != WarrantyPartStatus.RETURNED)
                .mapToLong(p -> p.getUnitCost() * p.getQuantity())
                .sum();
        req.setTotalCost(grandTotal);
        requests.save(req);

        if (systemLogPublisher != null) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.WARRANTY)
                    .action(SystemLogAction.UPDATE)
                    .resourceType("WARRANTY_REQUEST")
                    .resourceId(req.getId())
                    .resourceCode(req.getRequestCode())
                    .description("Thêm linh kiện/dịch vụ cho phiếu bảo hành " + req.getRequestCode())
                    .detailMap(SystemLogPublisher.details(
                            "partId", part.getId(),
                            "type", partType.name(),
                            "productId", productId,
                            "quantity", qty,
                            "unitCost", finalUnitCost
                    ))
                    .build());
        }

        return buildRequestResponse(req);
    }

    // ==================== 3. GÁN SERIAL CHO LINH KIỆN TỪ KHO ====================

    @Transactional
    public AdminWarrantyRequestResponse assignSerialsToPart(Long requestId, Long partId, WarrantyPartAssignSerialsRequest req) {
        WarrantyRequest warrantyReq = requests.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Phiếu bảo hành", "id", requestId));

        if (warrantyReq.getStatus() == WarrantyRequestStatus.COMPLETED || warrantyReq.getStatus() == WarrantyRequestStatus.REJECTED) {
            throw new BadRequestException("Phiếu bảo hành đã hoàn tất hoặc bị từ chối, không thể gán serial.");
        }

        WarrantyPart part = parts.findById(partId)
                .orElseThrow(() -> new ResourceNotFoundException("Linh kiện bảo hành", "id", partId));

        if (!Objects.equals(part.getWarrantyRequestId(), requestId)) {
            throw new BadRequestException("Linh kiện không thuộc phiếu bảo hành này.");
        }

        if (part.getStatus() != WarrantyPartStatus.PENDING && part.getStatus() != WarrantyPartStatus.RESERVED) {
            throw new BadRequestException("Chỉ có thể gán serial cho linh kiện ở trạng thái PENDING hoặc RESERVED.");
        }

        if (part.getProductId() == null) {
            throw new BadRequestException("Linh kiện này không gắn sản phẩm cụ thể nên không cần gán serial kho.");
        }

        Set<Long> serialIds = new HashSet<>();
        if (req.productSerialIds() != null && !req.productSerialIds().isEmpty()) {
            serialIds.addAll(req.productSerialIds());
        }
        if (req.serialNumbers() != null && !req.serialNumbers().isEmpty()) {
            for (String sn : req.serialNumbers()) {
                if (sn != null && !sn.isBlank()) {
                    productSerials.findFirstBySerialNumberAndIsTerminatedFalse(sn.trim())
                            .ifPresent(ps -> serialIds.add(ps.getId()));
                }
            }
        }

        if (serialIds.size() != part.getQuantity()) {
            throw new BadRequestException("Số lượng serial (" + serialIds.size() + ") phải khớp với số lượng linh kiện (" + part.getQuantity() + ").");
        }

        if (warrantyReq.getResolutionType() == WarrantyResolutionType.EXCHANGE_1_1 && part.getType() == WarrantyPartType.WARRANTY) {
            OriginDeviceContext originCtx = resolveOriginDeviceContext(warrantyReq.getWarrantyId());
            if (part.getQuantity() != 1 || originCtx.productId() == null || !Objects.equals(part.getProductId(), originCtx.productId())) {
                throw new BadRequestException("Linh kiện đổi mới 1:1 phải khớp sản phẩm gốc và có số lượng đúng bằng 1.");
            }
            if (originCtx.currentActiveSerialId() != null && serialIds.contains(originCtx.currentActiveSerialId())) {
                throw new BadRequestException("Serial thay thế mới không được trùng với serial hiện tại của thiết bị.");
            }
        }

        Set<Long> affectedProductIds = new HashSet<>();
        if (part.getProductId() != null) {
            affectedProductIds.add(part.getProductId());
        }

        // Hoàn trả serial cũ nếu trước đó đã gán (để gán bộ serial mới)
        List<WarrantyPartSerial> oldLinks = partSerials.findByWarrantyPartId(partId);
        for (WarrantyPartSerial link : oldLinks) {
            productSerials.findById(link.getProductSerialId()).ifPresent(ps -> {
                if (ps.getStatus() == ProductSerialStatus.USING_BY_TECHNICAL) {
                    ps.setStatus(ProductSerialStatus.IN_STOCK);
                    productSerials.save(ps);
                }
            });
        }
        partSerials.deleteByWarrantyPartId(partId);

        // Khóa bi quan và kiểm tra các serial mới
        List<ProductSerial> locked = productSerials.lockByIds(serialIds);
        if (locked.size() != serialIds.size()) {
            throw new BadRequestException("Một số serial không tìm thấy trong hệ thống.");
        }

        for (ProductSerial ps : locked) {
            if (ps.isTerminated() || ps.getStatus() != ProductSerialStatus.IN_STOCK
                    || !Objects.equals(ps.getProductId(), part.getProductId())) {
                throw new BadRequestException("Serial không hợp lệ hoặc không còn trong kho: " + ps.getSerialNumber());
            }
            ps.setStatus(ProductSerialStatus.USING_BY_TECHNICAL);
            productSerials.save(ps);

            var link = new WarrantyPartSerial();
            link.setWarrantyPartId(part.getId());
            link.setProductSerialId(ps.getId());
            partSerials.save(link);
        }

        part.setStatus(WarrantyPartStatus.RESERVED);
        parts.save(part);
        syncProductStockIfPresent(affectedProductIds);

        if (systemLogPublisher != null) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.WARRANTY)
                    .action(SystemLogAction.ASSIGN_SERIAL)
                    .resourceType("WARRANTY_REQUEST")
                    .resourceId(warrantyReq.getId())
                    .resourceCode(warrantyReq.getRequestCode())
                    .description("Gán serial linh kiện thay thế cho phiếu bảo hành " + warrantyReq.getRequestCode())
                    .detailMap(Map.of("partId", part.getId(), "serialCount", locked.size()))
                    .build());
        }

        return buildRequestResponse(warrantyReq);
    }

    @Transactional
    public AdminWarrantyRequestResponse removeSerialFromPart(Long requestId, Long partId, Long productSerialId) {
        WarrantyRequest warrantyReq = requests.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Phiếu bảo hành", "id", requestId));
        if (warrantyReq.getStatus() == WarrantyRequestStatus.COMPLETED || warrantyReq.getStatus() == WarrantyRequestStatus.REJECTED) {
            throw new BadRequestException("Phiếu bảo hành đã hoàn tất hoặc bị từ chối, không thể tháo serial.");
        }
        WarrantyPart part = parts.findById(partId)
                .orElseThrow(() -> new ResourceNotFoundException("Linh kiện bảo hành", "id", partId));

        var linkOpt = partSerials.findByWarrantyPartIdAndProductSerialId(partId, productSerialId);
        boolean releasedToStock = false;
        if (linkOpt.isPresent()) {
            partSerials.delete(linkOpt.get());
            Optional<ProductSerial> psOpt = productSerials.findById(productSerialId);
            if (psOpt.isPresent() && psOpt.get().getStatus() == ProductSerialStatus.USING_BY_TECHNICAL) {
                ProductSerial ps = psOpt.get();
                ps.setStatus(ProductSerialStatus.IN_STOCK);
                productSerials.save(ps);
                releasedToStock = true;
            }
        }

        List<WarrantyPartSerial> remaining = partSerials.findByWarrantyPartId(partId);
        if (remaining.isEmpty()) {
            part.setStatus(WarrantyPartStatus.PENDING);
            parts.save(part);
        }
        if (releasedToStock && part.getProductId() != null) {
            syncProductStockIfPresent(List.of(part.getProductId()));
        }

        if (systemLogPublisher != null) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.WARRANTY)
                    .action(SystemLogAction.ASSIGN_SERIAL)
                    .resourceType("WARRANTY_REQUEST")
                    .resourceId(warrantyReq.getId())
                    .resourceCode(warrantyReq.getRequestCode())
                    .description("Tháo serial linh kiện khỏi phiếu bảo hành " + warrantyReq.getRequestCode())
                    .detailMap(SystemLogPublisher.details(
                            "partId", partId,
                            "productSerialId", productSerialId
                    ))
                    .build());
        }

        return buildRequestResponse(warrantyReq);
    }

    // ==================== 4. SPARE PARTS ====================

    public PageResponse<AdminSparePartResponse> getAllSpareParts(String keyword, WarrantyPartStatus status, Pageable pageable) {
        List<WarrantyPart> all = parts.findAllOrderByCreatedDateDesc();

        List<AdminSparePartResponse> mapped = all.stream()
                .map(this::buildSparePartResponse)
                .filter(res -> {
                    if (status != null && res.status() != status) {
                        return false;
                    }
                    if (keyword != null && !keyword.isBlank()) {
                        String kw = keyword.trim().toLowerCase();
                        boolean match = (res.requestCode() != null && res.requestCode().toLowerCase().contains(kw))
                                || (res.productName() != null && res.productName().toLowerCase().contains(kw))
                                || (res.productCode() != null && res.productCode().toLowerCase().contains(kw))
                                || (res.assignedTechnician() != null && res.assignedTechnician().toLowerCase().contains(kw));
                        if (!match) return false;
                    }
                    return true;
                })
                .collect(Collectors.toList());

        int totalElements = mapped.size();
        int page = pageable.getPageNumber();
        int size = pageable.getPageSize();
        int fromIndex = Math.min(page * size, totalElements);
        int toIndex = Math.min(fromIndex + size, totalElements);
        List<AdminSparePartResponse> content = mapped.subList(fromIndex, toIndex);
        int totalPages = (int) Math.ceil((double) totalElements / size);

        return PageResponse.<AdminSparePartResponse>builder()
                .content(content)
                .pageNumber(page)
                .pageSize(size)
                .totalElements(totalElements)
                .totalPages(totalPages)
                .first(page == 0)
                .last(page >= totalPages - 1)
                .empty(content.isEmpty())
                .build();
    }

    @Transactional
    public AdminSparePartResponse updateSparePartStatus(Long partId, WarrantyPartStatus status) {
        WarrantyPart part = parts.findById(partId)
                .orElseThrow(() -> new ResourceNotFoundException("Linh kiện bảo hành", "id", partId));
        WarrantyPartStatus oldStatus = part.getStatus();
        part.setStatus(status);
        WarrantyPart saved = parts.save(part);
        if (systemLogPublisher != null) {
            WarrantyRequest req = saved.getWarrantyRequestId() != null
                    ? requests.findById(saved.getWarrantyRequestId()).orElse(null)
                    : null;
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.WARRANTY)
                    .action(SystemLogAction.UPDATE_STATUS)
                    .resourceType("WARRANTY_REQUEST")
                    .resourceId(req != null ? req.getId() : saved.getWarrantyRequestId())
                    .resourceCode(req != null ? req.getRequestCode() : null)
                    .description("Cập nhật trạng thái linh kiện bảo hành #" + saved.getId() + " từ " + oldStatus + " sang " + status)
                    .detailMap(SystemLogPublisher.details(
                            "partId", saved.getId(),
                            "oldStatus", oldStatus != null ? oldStatus.name() : null,
                            "newStatus", status != null ? status.name() : null
                    ))
                    .build());
        }
        return buildSparePartResponse(saved);
    }

    // ==================== 5. TIMELINE HISTORY ====================

    public WarrantyHistoryResponse getWarrantyHistoryBySerial(String serialNumber) {
        if (serialNumber == null || serialNumber.isBlank()) {
            throw new BadRequestException("Số serial không được để trống.");
        }
        String cleanSerial = serialNumber.trim();
        Instant now = Instant.now();
        Optional<List<Warranty>> wsOpt = findWarrantiesBySerial(cleanSerial);
        if (wsOpt.isEmpty()) {
            ProductSerial ps = productSerials.findFirstBySerialNumberIgnoreCase(cleanSerial)
                    .orElseThrow(() -> new ResourceNotFoundException("Thiết bị với số serial", "serialNumber", cleanSerial));
            return buildNoWarrantyHistoryResponse(ps);
        }

        List<Warranty> ws = wsOpt.get();
        Warranty w = selectPrimaryWarranty(ws, now);
        ProductSerial queriedSerial = productSerials.findFirstBySerialNumberIgnoreCase(cleanSerial).orElse(null);
        AdminWarrantyResponse wRes = buildWarrantyResponse(w, now, queriedSerial);

        List<Long> warrantyIds = ws.stream().map(Warranty::getId).toList();
        List<WarrantyRequest> reqs = warrantyIds.isEmpty()
                ? requests.findBySerialNumber(cleanSerial)
                : requests.findByWarrantyIdInOrderByCreatedDateAsc(warrantyIds);

        Instant purchaseDate = w.getStartDate();
        if (w.getOrderItemSerialId() != null) {
            Optional<OrderItemSerial> oisOpt = orderItemSerials.findById(w.getOrderItemSerialId());
            if (oisOpt.isPresent() && oisOpt.get().getOrderItemId() != null) {
                Optional<OrderItem> oiOpt = orderItems.findById(oisOpt.get().getOrderItemId());
                if (oiOpt.isPresent() && oiOpt.get().getOrder() != null && oiOpt.get().getOrder().getCreatedDate() != null) {
                    purchaseDate = oiOpt.get().getOrder().getCreatedDate();
                }
            }
        }

        List<WarrantyHistoryResponse.TimelineEvent> timeline = new ArrayList<>();

        // Event 1: Sale & activation
        timeline.add(new WarrantyHistoryResponse.TimelineEvent(
                "evt-sale-" + w.getId(),
                w.getStartDate(),
                "Bàn giao thiết bị & Kích hoạt bảo hành",
                "Đơn hàng " + (wRes.orderCode() != null ? wRes.orderCode() : "") + " xuất kho thành công. Chính sách: \"" +
                        (wRes.policyName() != null ? wRes.policyName() : "Tiêu chuẩn") + "\" (" + wRes.durationDays() + " ngày).",
                "Hệ thống kho & bán hàng",
                "SALE",
                "blue"
        ));

        // Request events
        for (WarrantyRequest r : reqs) {
            timeline.add(new WarrantyHistoryResponse.TimelineEvent(
                    "evt-intake-" + r.getId(),
                    r.getCreatedDate(),
                    "Tiếp nhận yêu cầu bảo hành (" + r.getRequestCode() + ")",
                    "Hiện tượng lỗi: " + (r.getIssueDescription() != null ? r.getIssueDescription() : "Không ghi chú"),
                    wRes.customerName() != null ? wRes.customerName() : "Khách hàng",
                    "INTAKE",
                    "amber"
            ));

            if (r.getInspectionNotes() != null && !r.getInspectionNotes().isBlank()) {
                String techName = "Kỹ thuật viên";
                if (r.getTechnicianId() != null) {
                    techName = users.findById(r.getTechnicianId()).map(User::getFullName).orElse(techName);
                }
                timeline.add(new WarrantyHistoryResponse.TimelineEvent(
                        "evt-insp-" + r.getId(),
                        r.getLastModifiedDate() != null ? r.getLastModifiedDate() : r.getCreatedDate(),
                        "Giám định kỹ thuật & Chẩn đoán lỗi",
                        r.getInspectionNotes(),
                        techName,
                        "INSPECTION",
                        "purple"
                ));
            }

            List<WarrantyPart> rParts = parts.findByWarrantyRequestId(r.getId());
            if (!rParts.isEmpty()) {
                String partsDesc = rParts.stream()
                        .map(p -> {
                            String pName = p.getProductId() != null ?
                                    products.findById(p.getProductId()).map(Product::getName).orElse("Linh kiện #" + p.getProductId())
                                    : "Dịch vụ sửa chữa";
                            return "[" + getPartTypeName(p.getType()) + "] " + pName + " (SL: " + p.getQuantity() + ")";
                        })
                        .collect(Collectors.joining("; "));
                timeline.add(new WarrantyHistoryResponse.TimelineEvent(
                        "evt-part-" + r.getId(),
                        r.getLastModifiedDate() != null ? r.getLastModifiedDate() : r.getCreatedDate(),
                        "Linh kiện & chi phí kỹ thuật",
                        partsDesc,
                        "Kho linh kiện & kỹ thuật",
                        "PARTS",
                        "cyan"
                ));
            }

            if (r.getSolution() != null && !r.getSolution().isBlank()) {
                String techName = "Kỹ thuật viên";
                if (r.getTechnicianId() != null) {
                    techName = users.findById(r.getTechnicianId()).map(User::getFullName).orElse(techName);
                }
                timeline.add(new WarrantyHistoryResponse.TimelineEvent(
                        "evt-sol-" + r.getId(),
                        r.getCompletedAt() != null ? r.getCompletedAt() : r.getLastModifiedDate(),
                        "Xử lý thành công & Kiểm thử hoàn tất",
                        r.getSolution(),
                        techName,
                        "REPAIR",
                        "emerald"
                ));
            }

            if (r.getStatus() == WarrantyRequestStatus.COMPLETED
                    && r.getResolutionType() == WarrantyResolutionType.EXCHANGE_1_1
                    && r.getDefectiveSerialId() != null
                    && r.getReplacementSerialId() != null) {
                String defSn = lookupSerialNumber(r.getDefectiveSerialId());
                String repSn = lookupSerialNumber(r.getReplacementSerialId());
                timeline.add(new WarrantyHistoryResponse.TimelineEvent(
                        "evt-exch-" + r.getId(),
                        r.getExchangedAt() != null ? r.getExchangedAt()
                                : (r.getCompletedAt() != null ? r.getCompletedAt() : Instant.now()),
                        "Đổi mới 1:1 do lỗi nhà cung cấp (" + r.getRequestCode() + ")",
                        "Thu hồi serial lỗi " + (defSn != null ? defSn : "#" + r.getDefectiveSerialId())
                                + " (DEFECTIVE) và cấp mới serial " + (repSn != null ? repSn : "#" + r.getReplacementSerialId())
                                + " (kế thừa bảo hành gốc).",
                        "Trung tâm kỹ thuật & Kho",
                        "PARTS",
                        "cyan"
                ));
            }

            if (r.getStatus() == WarrantyRequestStatus.COMPLETED) {
                String invoiceSuffix = "";
                if (invoiceRepository != null) {
                    invoiceSuffix = invoiceRepository.findFirstByWarrantyRequestIdOrderByCreatedDateDesc(r.getId())
                            .filter(inv -> inv.getStatus() != InvoiceStatus.CANCELED)
                            .map(inv -> " · Hóa đơn: " + inv.getCode())
                            .orElse("");
                }
                timeline.add(new WarrantyHistoryResponse.TimelineEvent(
                        "evt-comp-" + r.getId(),
                        r.getCompletedAt() != null ? r.getCompletedAt() : Instant.now(),
                        "Bàn giao thiết bị cho khách hàng",
                        "Phiếu bảo hành " + r.getRequestCode() + " đã hoàn tất. Tổng thanh toán: " + String.format("%,d đ", r.getTotalCost()) + invoiceSuffix,
                        "Nhân viên dịch vụ khách hàng",
                        "COMPLETE",
                        "green"
                ));
            }
        }

        if ("VOIDED".equals(wRes.status())) {
            timeline.add(new WarrantyHistoryResponse.TimelineEvent(
                    "evt-voided-" + w.getId(),
                    w.getLastModifiedDate() != null ? w.getLastModifiedDate() : now,
                    "Hủy hiệu lực bảo hành",
                    "Gói bảo hành của thiết bị đã bị thu hồi hoặc chấm dứt hiệu lực.",
                    "Quản trị viên",
                    "VOIDED",
                    "gray"
            ));
        } else if ("EXPIRED".equals(wRes.status()) && w.getEndDate() != null) {
            timeline.add(new WarrantyHistoryResponse.TimelineEvent(
                    "evt-expired-" + w.getId(),
                    w.getEndDate(),
                    "Hết thời hạn bảo hành",
                    "Thời hạn bảo hành theo chính sách \"" + wRes.policyName() + "\" đã kết thúc.",
                    "Hệ thống bảo hành",
                    "EXPIRED",
                    "red"
            ));
        }

        return new WarrantyHistoryResponse(
                wRes.serialNumber(),
                wRes.productName(),
                wRes.productCode(),
                wRes.customerName(),
                wRes.customerPhone(),
                wRes.orderCode(),
                purchaseDate,
                w.getStartDate(),
                w.getEndDate(),
                wRes.policyName(),
                wRes.status(),
                reqs.size(),
                timeline
        );
    }

    private WarrantyHistoryResponse buildNoWarrantyHistoryResponse(ProductSerial ps) {
        OrderItemSerial ois = orderItemSerials.findFirstByProductSerialIdOrderByIdDesc(ps.getId()).orElse(null);
        OrderItem oi = (ois != null && ois.getOrderItemId() != null)
                ? orderItems.findById(ois.getOrderItemId()).orElse(null)
                : null;
        Order rawOrder = oi != null ? oi.getOrder() : null;
        Order order = (rawOrder != null
                && rawOrder.getStatus() != OrderStatus.CANCELLED
                && rawOrder.getStatus() != OrderStatus.REJECTED
                && rawOrder.getStatus() != OrderStatus.RETURNED)
                ? rawOrder
                : null;

        Long productId = ps.getProductId() != null ? ps.getProductId() : (oi != null ? oi.getProductId() : null);
        Product product = productId != null ? products.findById(productId).orElse(null) : null;
        String productName = product != null ? product.getName() : "Sản phẩm";
        String productCode = product != null && product.getCode() != null ? product.getCode() : "";

        String orderCode = order != null && order.getCode() != null ? order.getCode() : "";
        Instant purchaseDate = order != null ? order.getCreatedDate() : null;
        User customer = (order != null && order.getUserId() != null)
                ? users.findById(order.getUserId()).orElse(null)
                : null;
        String customerName = customer != null && customer.getFullName() != null ? customer.getFullName() : "";
        String customerPhone = customer != null && customer.getPhoneNumber() != null ? customer.getPhoneNumber() : "";

        return new WarrantyHistoryResponse(
                ps.getSerialNumber(),
                productName,
                productCode,
                customerName,
                customerPhone,
                orderCode,
                purchaseDate,
                null,
                null,
                "Không có bảo hành được kích hoạt",
                "NO_WARRANTY",
                0,
                List.of()
        );
    }

    // ==================== HELPER BUILDERS ====================

    private Optional<List<Warranty>> findWarrantiesBySerial(String serialNumber) {
        String cleanSerial = serialNumber != null ? serialNumber.trim() : "";
        List<Warranty> list = warranties.findBySerialNumber(cleanSerial);
        if (!list.isEmpty()) {
            Long targetOisId = list.get(0).getOrderItemSerialId();
            return Optional.of(list.stream()
                    .filter(w -> Objects.equals(w.getOrderItemSerialId(), targetOisId))
                    .toList());
        }
        List<WarrantyPartSerial> replacementLinks = partSerials.findByReplacementSerialNumber(
                cleanSerial, WarrantyPartStatus.INSTALLED);
        if (!replacementLinks.isEmpty()) {
            WarrantyPartSerial wps = replacementLinks.get(0);
            WarrantyPart part = parts.findById(wps.getWarrantyPartId()).orElse(null);
            if (part != null) {
                WarrantyRequest req = requests.findById(part.getWarrantyRequestId()).orElse(null);
                if (req != null) {
                    Warranty origin = warranties.findById(req.getWarrantyId()).orElse(null);
                    if (origin != null) {
                        List<Warranty> byOis = origin.getOrderItemSerialId() != null
                                ? warranties.findByOrderItemSerialId(origin.getOrderItemSerialId())
                                : List.of(origin);
                        return Optional.of(byOis.isEmpty() ? List.of(origin) : byOis);
                    }
                }
            }
        }
        return Optional.empty();
    }

    private List<Warranty> resolveWarrantiesBySerial(String serialNumber) {
        return findWarrantiesBySerial(serialNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Bảo hành cho serial", "serialNumber", serialNumber));
    }

    private Warranty selectPrimaryWarranty(List<Warranty> list, Instant now) {
        return list.stream()
                .sorted(Comparator
                        .comparing((Warranty w) -> w.isStatus() && w.getEndDate() != null && now.isBefore(w.getEndDate())).reversed()
                        .thenComparing(Warranty::isStatus, Comparator.reverseOrder())
                        .thenComparing(Warranty::getEndDate, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(Warranty::getId, Comparator.reverseOrder()))
                .findFirst()
                .orElseThrow();
    }

    private String getPartTypeName(WarrantyPartType type) {
        if (type == null) return "Bảo hành";
        return switch (type) {
            case WARRANTY -> "Bảo hành";
            case REPAIR -> "Sửa chữa tính phí";
            case UPGRADE -> "Nâng cấp mua mới";
        };
    }

    private AdminWarrantyResponse buildWarrantyResponse(Warranty w, Instant now) {
        return buildWarrantyResponse(w, now, null);
    }

    private AdminWarrantyResponse buildWarrantyResponse(Warranty w, Instant now, ProductSerial queriedSerial) {
        String serialNumber = "";
        Long productSerialId = null;
        ProductSerial originPs = null;
        Long productId = null;
        String productName = "Sản phẩm bảo hành";
        String productCode = "";
        String brandName = "";
        String categoryName = "";
        Long orderId = null;
        String orderCode = "";
        Long customerId = null;
        String customerName = "Khách hàng";
        String customerPhone = "";
        String customerEmail = "";

        if (w.getOrderItemSerialId() != null) {
            Optional<OrderItemSerial> oisOpt = orderItemSerials.findById(w.getOrderItemSerialId());
            if (oisOpt.isPresent()) {
                OrderItemSerial ois = oisOpt.get();
                productSerialId = ois.getProductSerialId();
                if (productSerialId != null) {
                    Optional<ProductSerial> psOpt = productSerials.findById(productSerialId);
                    if (psOpt.isPresent()) {
                        originPs = psOpt.get();
                        serialNumber = originPs.getSerialNumber();
                    }
                }
                if (ois.getOrderItemId() != null) {
                    Optional<OrderItem> oiOpt = orderItems.findById(ois.getOrderItemId());
                    if (oiOpt.isPresent()) {
                        OrderItem oi = oiOpt.get();
                        productId = oi.getProductId();
                        if (productId != null) {
                            Optional<Product> pOpt = products.findById(productId);
                            if (pOpt.isPresent()) {
                                Product p = pOpt.get();
                                productName = p.getName();
                                productCode = p.getCode();
                                if (p.getBrandId() != null) {
                                    brandName = brands.findById(p.getBrandId()).map(b -> b.getName()).orElse("");
                                }
                                List<ProductCategory> catLinks = productCategories.findByProductIdIn(List.of(productId));
                                if (!catLinks.isEmpty()) {
                                    Long catId = catLinks.stream()
                                            .filter(ProductCategory::isPrimary)
                                            .map(ProductCategory::getCategoryId)
                                            .findFirst()
                                            .orElse(catLinks.get(0).getCategoryId());
                                    categoryName = categories.findById(catId).map(Category::getName).orElse("");
                                }
                            }
                        }
                        if (oi.getOrder() != null) {
                            orderId = oi.getOrder().getId();
                            orderCode = oi.getOrder().getCode();
                            customerId = oi.getOrder().getUserId();
                            if (customerId != null) {
                                Optional<User> uOpt = users.findById(customerId);
                                if (uOpt.isPresent()) {
                                    User u = uOpt.get();
                                    customerName = u.getFullName();
                                    customerPhone = u.getPhoneNumber() != null ? u.getPhoneNumber() : "";
                                    customerEmail = u.getEmail() != null ? u.getEmail() : "";
                                }
                            }
                        }
                    }
                }
            }
        }

        String policyName = "Chính sách tiêu chuẩn";
        int durationDays = 365;
        if (w.getWarrantyPolicyId() != null) {
            Optional<WarrantyPolicy> wpOpt = policies.findById(w.getWarrantyPolicyId());
            if (wpOpt.isPresent()) {
                WarrantyPolicy wp = wpOpt.get();
                policyName = wp.getName();
                durationDays = wp.getDurationDays();
            }
        }

        long requestsCount = requests.countByWarrantyId(w.getId());
        String currentActiveSerialNumber = serialNumber;
        ProductSerial latestActivePs = originPs;
        if (w.getOrderItemSerialId() != null) {
            Long latestActiveId = requests.findCompletedExchangesByOrderItemSerialId(w.getOrderItemSerialId()).stream()
                    .map(WarrantyRequest::getReplacementSerialId)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .orElse(null);
            if (latestActiveId != null) {
                ProductSerial activePs = productSerials.findById(latestActiveId).orElse(null);
                if (activePs != null) {
                    latestActivePs = activePs;
                    if (activePs.getSerialNumber() != null && !activePs.getSerialNumber().isBlank()) {
                        currentActiveSerialNumber = activePs.getSerialNumber();
                    }
                }
            }
        }

        ProductSerial targetSerial = queriedSerial != null ? queriedSerial : latestActivePs;
        boolean serialReturnedAndTerminated = WarrantyTerminationService.isReturnedAndTerminated(targetSerial);

        Long displayProductSerialId = (queriedSerial != null && queriedSerial.getId() != null)
                ? queriedSerial.getId()
                : productSerialId;
        String displaySerialNumber = (queriedSerial != null && queriedSerial.getSerialNumber() != null && !queriedSerial.getSerialNumber().isBlank())
                ? queriedSerial.getSerialNumber()
                : serialNumber;

        boolean retiredByExchange = displayProductSerialId != null
                && requests.existsByDefectiveSerialIdAndStatus(displayProductSerialId, WarrantyRequestStatus.COMPLETED);

        boolean isActive = !serialReturnedAndTerminated && w.isStatus() && w.getEndDate() != null && now.isBefore(w.getEndDate());
        long remainingDays = isActive ? Duration.between(now, w.getEndDate()).toDays() : 0L;

        String statusStr;
        if (!w.isStatus() || serialReturnedAndTerminated) {
            statusStr = "VOIDED";
        } else if (w.getEndDate() == null || !now.isBefore(w.getEndDate())) {
            statusStr = "EXPIRED";
        } else if (w.getEndDate().isBefore(now.plus(30, ChronoUnit.DAYS))) {
            statusStr = "EXPIRING_SOON";
        } else {
            statusStr = "ACTIVE";
        }

        return new AdminWarrantyResponse(
                w.getId(),
                w.getOrderItemSerialId(),
                orderId,
                orderCode,
                displayProductSerialId != null ? displayProductSerialId : 0L,
                displaySerialNumber,
                productId,
                productName,
                productCode,
                brandName,
                categoryName,
                customerId,
                customerName,
                customerPhone,
                customerEmail,
                w.getWarrantyPolicyId(),
                policyName,
                durationDays,
                w.getStartDate(),
                w.getEndDate(),
                isActive,
                statusStr,
                remainingDays,
                w.getNote(),
                requestsCount,
                retiredByExchange,
                currentActiveSerialNumber
        );
    }

    private AdminWarrantyRequestResponse buildRequestResponse(WarrantyRequest r) {
        String serialNumber = "";
        Long productId = null;
        String productName = "Sản phẩm";
        String productCode = "";
        String orderCode = "";
        Long orderId = null;

        if (r.getWarrantyId() != null) {
            Optional<Warranty> wOpt = warranties.findById(r.getWarrantyId());
            if (wOpt.isPresent()) {
                AdminWarrantyResponse wRes = buildWarrantyResponse(wOpt.get(), Instant.now());
                serialNumber = wRes.serialNumber();
                productId = wRes.productId();
                productName = wRes.productName();
                productCode = wRes.productCode();
                orderCode = wRes.orderCode();
                orderId = wRes.orderId();
            }
        }

        String customerName = "Khách hàng";
        String customerPhone = "";
        String customerEmail = "";
        if (r.getCustomerId() != null) {
            Optional<User> uOpt = users.findById(r.getCustomerId());
            if (uOpt.isPresent()) {
                User u = uOpt.get();
                customerName = u.getFullName();
                customerPhone = u.getPhoneNumber() != null ? u.getPhoneNumber() : "";
                customerEmail = u.getEmail() != null ? u.getEmail() : "";
            }
        }

        String techName = null;
        String techPhone = null;
        if (r.getTechnicianId() != null) {
            Optional<User> tOpt = users.findById(r.getTechnicianId());
            if (tOpt.isPresent()) {
                User t = tOpt.get();
                techName = t.getFullName();
                techPhone = t.getPhoneNumber();
            }
        }

        List<WarrantyPart> rParts = parts.findByWarrantyRequestId(r.getId());
        List<AdminWarrantyRequestResponse.Part> mappedParts = rParts.stream().map(p -> {
            String pName = "Dịch vụ sửa chữa";
            String pCode = "";
            if (p.getProductId() != null) {
                Optional<Product> prodOpt = products.findById(p.getProductId());
                if (prodOpt.isPresent()) {
                    pName = prodOpt.get().getName();
                    pCode = prodOpt.get().getCode();
                }
            }
            List<WarrantyPartSerial> links = partSerials.findByWarrantyPartId(p.getId());
            List<Long> serialIds = links.stream().map(WarrantyPartSerial::getProductSerialId).collect(Collectors.toList());
            List<String> serialNums = new ArrayList<>();
            for (Long sId : serialIds) {
                productSerials.findById(sId).ifPresent(ps -> serialNums.add(ps.getSerialNumber()));
            }

            return new AdminWarrantyRequestResponse.Part(
                    p.getId(),
                    p.getWarrantyRequestId(),
                    p.getType(),
                    getPartTypeName(p.getType()),
                    p.getProductId(),
                    pName,
                    pCode,
                    p.getQuantity(),
                    p.getOriginalPrice(),
                    p.getWarrantyCoveragePercent(),
                    p.getUnitCost(),
                    p.getUnitCost() * p.getQuantity(),
                    p.getStatus(),
                    serialIds,
                    serialNums
            );
        }).collect(Collectors.toList());

        Invoice activeInvoice = invoiceRepository != null
                ? invoiceRepository.findFirstByWarrantyRequestIdOrderByCreatedDateDesc(r.getId())
                        .filter(inv -> inv.getStatus() != InvoiceStatus.CANCELED)
                        .orElse(null)
                : null;

        String defectiveSerialNumber = lookupSerialNumber(r.getDefectiveSerialId());
        String replacementSerialNumber = lookupSerialNumber(r.getReplacementSerialId());

        return new AdminWarrantyRequestResponse(
                r.getId(),
                r.getRequestCode(),
                r.getWarrantyId(),
                serialNumber,
                productId,
                productName,
                productCode,
                orderCode,
                orderId,
                r.getCustomerId(),
                customerName,
                customerPhone,
                customerEmail,
                r.getTechnicianId(),
                techName,
                techPhone,
                r.getIssueDescription(),
                "Thân máy và linh kiện kèm theo",
                "Ngoại quan theo biên bản tiếp nhận",
                r.getInspectionNotes(),
                r.getFaultType() != null ? r.getFaultType().name() : null,
                r.getResolutionType() != null ? r.getResolutionType().name() : WarrantyResolutionType.REPAIR.name(),
                r.getDefectiveSerialId(),
                defectiveSerialNumber,
                r.getReplacementSerialId(),
                replacementSerialNumber,
                r.getExchangedAt(),
                r.getSolution(),
                r.getStatus(),
                r.getTotalCost(),
                r.getCompletedAt(),
                r.getCreatedDate(),
                r.getLastModifiedDate(),
                activeInvoice != null ? activeInvoice.getId() : null,
                activeInvoice != null ? activeInvoice.getCode() : null,
                activeInvoice != null ? activeInvoice.getInvoiceDate() : null,
                mappedParts
        );
    }

    private AdminWarrantyRequestResponse executeOneToOneExchange(
            WarrantyRequest req,
            OriginDeviceContext originCtx,
            WarrantyPart exchangePart,
            Long newSerialId,
            List<WarrantyPart> allParts,
            Instant now,
            boolean requireReservedNewSerial
    ) {
        Long oldSerialId = originCtx.currentActiveSerialId();
        if (Objects.equals(oldSerialId, newSerialId)) {
            throw new BadRequestException("Serial thay thế mới không được trùng với serial hiện tại của thiết bị.");
        }

        List<Long> lockIds = oldSerialId < newSerialId
                ? List.of(oldSerialId, newSerialId)
                : List.of(newSerialId, oldSerialId);
        List<ProductSerial> lockedList = productSerials.lockByIds(lockIds);
        Map<Long, ProductSerial> lockedMap = lockedList.stream()
                .collect(Collectors.toMap(ProductSerial::getId, ps -> ps));

        ProductSerial oldSerial = lockedMap.get(oldSerialId);
        ProductSerial newSerial = lockedMap.get(newSerialId);

        if (oldSerial == null || oldSerial.isTerminated() || oldSerial.getStatus() != ProductSerialStatus.SOLD) {
            throw new BadRequestException("Serial gốc của thiết bị không ở trạng thái đã bán (SOLD), không thể thu hồi đổi 1:1.");
        }
        if (newSerial == null || newSerial.isTerminated() || !Objects.equals(newSerial.getProductId(), originCtx.productId())) {
            throw new BadRequestException("Serial thay thế không tồn tại, đã kết thúc hoặc không cùng model sản phẩm cần đổi 1:1.");
        }
        boolean validNewStatus = requireReservedNewSerial
                ? newSerial.getStatus() == ProductSerialStatus.USING_BY_TECHNICAL
                : (newSerial.getStatus() == ProductSerialStatus.IN_STOCK || newSerial.getStatus() == ProductSerialStatus.USING_BY_TECHNICAL);
        if (!validNewStatus) {
            throw new BadRequestException("Serial thay thế không ở trạng thái hợp lệ để xuất đổi 1:1: " + newSerial.getStatus());
        }

        ProductSerialStatus previousOldStatus = oldSerial.getStatus();
        ProductSerialStatus previousNewStatus = newSerial.getStatus();
        boolean leftInStock = previousNewStatus == ProductSerialStatus.IN_STOCK;

        // 1. Thu hồi serial cũ sang DEFECTIVE để chuyển luồng hoàn trả NCC; serial mới sang SOLD
        oldSerial.setStatus(ProductSerialStatus.DEFECTIVE);
        newSerial.setStatus(ProductSerialStatus.SOLD);
        productSerials.save(oldSerial);
        productSerials.save(newSerial);

        // 2. Hoàn tất tất cả các part hợp lệ trên phiếu (bao gồm exchangePart -> INSTALLED)
        for (WarrantyPart p : allParts) {
            if ((p.getType() == WarrantyPartType.WARRANTY || p.getType() == WarrantyPartType.UPGRADE)
                    && p.getStatus() == WarrantyPartStatus.PENDING
                    && !Objects.equals(p.getId(), exchangePart.getId())) {
                throw new BadRequestException("Linh kiện ID " + p.getId() + " (" + p.getType()
                        + ") chưa được thủ kho gán đủ serial để hoàn tất đóng ca.");
            }
        }
        for (WarrantyPart p : allParts) {
            if (p.getStatus() == WarrantyPartStatus.RESERVED
                    || p.getStatus() == WarrantyPartStatus.PENDING
                    || Objects.equals(p.getId(), exchangePart.getId())) {
                p.setStatus(WarrantyPartStatus.INSTALLED);
                parts.save(p);
            }
        }

        List<Long> otherPartIds = allParts.stream()
                .map(WarrantyPart::getId)
                .filter(id -> !Objects.equals(id, exchangePart.getId()))
                .toList();
        if (!otherPartIds.isEmpty()) {
            for (WarrantyPartSerial link : partSerials.findByWarrantyPartIdIn(otherPartIds)) {
                productSerials.findById(link.getProductSerialId()).ifPresent(ps -> {
                    ps.setStatus(ProductSerialStatus.SOLD);
                    productSerials.save(ps);
                });
            }
        }

        long totalCost = allParts.stream()
                .filter(p -> p.getStatus() != WarrantyPartStatus.CANCELLED
                        && p.getStatus() != WarrantyPartStatus.RETURNED)
                .mapToLong(p -> p.getUnitCost() * p.getQuantity())
                .sum();

        req.setDefectiveSerialId(oldSerial.getId());
        req.setReplacementSerialId(newSerial.getId());
        req.setExchangedAt(now);
        req.setCompletedAt(now);
        req.setStatus(WarrantyRequestStatus.COMPLETED);
        req.setTotalCost(totalCost);
        WarrantyRequest saved = requests.save(req);

        Invoice issuedInvoice = invoiceService != null
                ? invoiceService.createInvoiceForCompletedWarrantyRequest(saved, allParts)
                : null;

        if (leftInStock) {
            syncProductStockIfPresent(List.of(originCtx.productId()));
        }

        if (systemLogPublisher != null) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.WARRANTY)
                    .action(SystemLogAction.UPDATE_STATUS)
                    .resourceType("WARRANTY_REQUEST")
                    .resourceId(saved.getId())
                    .resourceCode(saved.getRequestCode())
                    .description("Hoàn tất đổi mới 1:1 cho phiếu " + saved.getRequestCode()
                            + " (thu hồi " + oldSerial.getSerialNumber() + " -> cấp mới " + newSerial.getSerialNumber() + ")")
                    .detailMap(SystemLogPublisher.details(
                            "defectiveSerial", oldSerial.getSerialNumber(),
                            "replacementSerial", newSerial.getSerialNumber(),
                            "invoiceCode", issuedInvoice != null ? issuedInvoice.getCode() : null
                    ))
                    .build());

            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.PRODUCT_SERIAL)
                    .action(SystemLogAction.UPDATE_STATUS)
                    .resourceType("PRODUCT_SERIAL")
                    .resourceId(oldSerial.getId())
                    .resourceCode(oldSerial.getSerialNumber())
                    .description("Thu hồi serial lỗi bảo hành 1:1 " + oldSerial.getSerialNumber()
                            + " từ " + previousOldStatus + " sang DEFECTIVE")
                    .detailMap(SystemLogPublisher.details(
                            "oldStatus", previousOldStatus.name(),
                            "newStatus", ProductSerialStatus.DEFECTIVE.name(),
                            "warrantyRequestCode", saved.getRequestCode()
                    ))
                    .build());

            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.PRODUCT_SERIAL)
                    .action(SystemLogAction.UPDATE_STATUS)
                    .resourceType("PRODUCT_SERIAL")
                    .resourceId(newSerial.getId())
                    .resourceCode(newSerial.getSerialNumber())
                    .description("Xuất đổi mới 1:1 serial " + newSerial.getSerialNumber()
                            + " từ " + previousNewStatus + " sang SOLD")
                    .detailMap(SystemLogPublisher.details(
                            "oldStatus", previousNewStatus.name(),
                            "newStatus", ProductSerialStatus.SOLD.name(),
                            "warrantyRequestCode", saved.getRequestCode()
                    ))
                    .build());
        }

        return buildRequestResponse(saved);
    }

    private ProductSerial resolveExchangeReplacementSerial(WarrantyExchangeRequest input) {
        if (input.replacementSerialId() != null) {
            return productSerials.findById(input.replacementSerialId())
                    .orElseThrow(() -> new ResourceNotFoundException("Serial thay thế", "id", input.replacementSerialId()));
        }
        if (input.replacementSerialNumber() != null && !input.replacementSerialNumber().isBlank()) {
            return productSerials.findFirstBySerialNumberIgnoreCase(input.replacementSerialNumber().trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Serial thay thế", "serialNumber", input.replacementSerialNumber()));
        }
        throw new BadRequestException("Vui lòng chọn hoặc nhập serial mới thay thế để đổi 1:1.");
    }

    private WarrantyPart ensureExchangePartExists(Long requestId, Long productId) {
        List<WarrantyPart> currentParts = parts.findByWarrantyRequestId(requestId);
        Optional<WarrantyPart> existing = currentParts.stream()
                .filter(p -> p.getStatus() != WarrantyPartStatus.CANCELLED
                        && p.getStatus() != WarrantyPartStatus.RETURNED
                        && p.getType() == WarrantyPartType.WARRANTY
                        && Objects.equals(p.getProductId(), productId)
                        && p.getQuantity() == 1)
                .findFirst();
        if (existing.isPresent()) {
            return existing.get();
        }
        Product product = products.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Sản phẩm", "id", productId));
        long price = product.getPrice() != null ? product.getPrice() : 0L;

        WarrantyPart part = new WarrantyPart();
        part.setWarrantyRequestId(requestId);
        part.setType(WarrantyPartType.WARRANTY);
        part.setProductId(productId);
        part.setQuantity(1);
        part.setOriginalPrice(price);
        part.setWarrantyCoveragePercent(100);
        part.setUnitCost(0L);
        part.setStatus(WarrantyPartStatus.PENDING);
        return parts.save(part);
    }

    private OriginDeviceContext resolveOriginDeviceContext(Long warrantyId) {
        if (warrantyId == null) {
            return new OriginDeviceContext(null, null, null, null);
        }
        Warranty w = warranties.findById(warrantyId).orElse(null);
        if (w == null || w.getOrderItemSerialId() == null) {
            return new OriginDeviceContext(w, null, null, null);
        }
        OrderItemSerial ois = orderItemSerials.findById(w.getOrderItemSerialId()).orElse(null);
        if (ois == null) {
            return new OriginDeviceContext(w, null, null, null);
        }
        Long productId = null;
        if (ois.getOrderItemId() != null) {
            productId = orderItems.findById(ois.getOrderItemId()).map(OrderItem::getProductId).orElse(null);
        }
        if (productId == null && ois.getProductSerialId() != null) {
            productId = productSerials.findById(ois.getProductSerialId()).map(ProductSerial::getProductId).orElse(null);
        }
        Long currentActiveSerialId = requests.findCompletedExchangesByOrderItemSerialId(ois.getId()).stream()
                .map(WarrantyRequest::getReplacementSerialId)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(ois.getProductSerialId());
        return new OriginDeviceContext(w, ois, productId, currentActiveSerialId);
    }

    private String lookupSerialNumber(Long productSerialId) {
        if (productSerialId == null) {
            return null;
        }
        return productSerials.findById(productSerialId).map(ProductSerial::getSerialNumber).orElse(null);
    }

    private void syncProductStockIfPresent(Collection<Long> productIds) {
        if (productStockService != null && productIds != null && !productIds.isEmpty()) {
            productStockService.syncProductStockStatus(productIds);
        }
    }

    private record OriginDeviceContext(
            Warranty warranty,
            OrderItemSerial orderItemSerial,
            Long productId,
            Long currentActiveSerialId
    ) {}

    private AdminSparePartResponse buildSparePartResponse(WarrantyPart p) {
        String requestCode = "";
        String techName = "Chưa phân công";
        Instant createdDate = p.getCreatedDate();
        if (p.getWarrantyRequestId() != null) {
            Optional<WarrantyRequest> reqOpt = requests.findById(p.getWarrantyRequestId());
            if (reqOpt.isPresent()) {
                WarrantyRequest req = reqOpt.get();
                requestCode = req.getRequestCode();
                if (req.getTechnicianId() != null) {
                    techName = users.findById(req.getTechnicianId()).map(User::getFullName).orElse(techName);
                }
            }
        }

        String productName = "Dịch vụ sửa chữa";
        String productCode = "";
        String productCategory = "Dịch vụ";
        if (p.getProductId() != null) {
            Optional<Product> prodOpt = products.findById(p.getProductId());
            if (prodOpt.isPresent()) {
                productName = prodOpt.get().getName();
                productCode = prodOpt.get().getCode();
                productCategory = "Linh kiện thay thế";
            }
        }

        List<WarrantyPartSerial> links = partSerials.findByWarrantyPartId(p.getId());
        List<String> serialNums = new ArrayList<>();
        for (WarrantyPartSerial link : links) {
            productSerials.findById(link.getProductSerialId()).ifPresent(ps -> serialNums.add(ps.getSerialNumber()));
        }

        long totalCost = p.getUnitCost() * p.getQuantity();

        return new AdminSparePartResponse(
                p.getId(),
                p.getWarrantyRequestId(),
                requestCode,
                p.getType(),
                getPartTypeName(p.getType()),
                p.getProductId(),
                productName,
                productCode,
                productCategory,
                p.getQuantity(),
                p.getOriginalPrice(),
                p.getWarrantyCoveragePercent(),
                p.getUnitCost(),
                totalCost,
                p.getStatus(),
                serialNums,
                techName,
                createdDate,
                p.getLastModifiedDate()
        );
    }
}
