package com.datn.pc_store.modules.warranty.service;

import com.datn.pc_store.common.dto.PageResponse;
import com.datn.pc_store.common.exception.BadRequestException;
import com.datn.pc_store.common.exception.ResourceNotFoundException;
import com.datn.pc_store.modules.brand.entity.Brand;
import com.datn.pc_store.modules.brand.repository.BrandRepository;
import com.datn.pc_store.modules.category.entity.Category;
import com.datn.pc_store.modules.category.repository.CategoryRepository;
import com.datn.pc_store.modules.goodsreceipt.entity.ProductSerial;
import com.datn.pc_store.modules.goodsreceipt.repository.ProductSerialRepository;
import com.datn.pc_store.modules.order.entity.Order;
import com.datn.pc_store.modules.order.entity.OrderItem;
import com.datn.pc_store.modules.order.entity.OrderItemSerial;
import com.datn.pc_store.modules.order.enums.OrderStatus;
import com.datn.pc_store.modules.order.repository.OrderItemRepository;
import com.datn.pc_store.modules.order.repository.OrderItemSerialRepository;
import com.datn.pc_store.modules.product.entity.Product;
import com.datn.pc_store.modules.product.entity.ProductCategory;
import com.datn.pc_store.modules.product.repository.ProductCategoryRepository;
import com.datn.pc_store.modules.product.repository.ProductRepository;
import com.datn.pc_store.modules.user.entity.User;
import com.datn.pc_store.modules.user.repository.UserRepository;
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
import com.datn.pc_store.modules.warranty.enums.WarrantyResolutionType;
import com.datn.pc_store.modules.warranty.repository.WarrantyPartRepository;
import com.datn.pc_store.modules.warranty.repository.WarrantyPartSerialRepository;
import com.datn.pc_store.modules.warranty.repository.WarrantyPolicyRepository;
import com.datn.pc_store.modules.warranty.repository.WarrantyRepository;
import com.datn.pc_store.modules.warranty.repository.WarrantyRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CustomerWarrantyService {

    private final WarrantyRepository warranties;
    private final WarrantyPolicyRepository policies;
    private final WarrantyRequestRepository requests;
    private final WarrantyPartRepository parts;
    private final WarrantyPartSerialRepository partSerials;
    private final OrderItemSerialRepository orderItemSerials;
    private final OrderItemRepository orderItems;
    private final ProductSerialRepository productSerials;
    private final ProductRepository products;
    private final BrandRepository brands;
    private final ProductCategoryRepository productCategories;
    private final CategoryRepository categories;
    private final UserRepository users;

    /**
     * Tra cứu thông tin bảo hành công khai theo số serial sản phẩm (hỗ trợ cả serial gốc và serial thay thế bảo hành).
     * Dữ liệu khách hàng và ghi chú nội bộ được che/làm sạch trước khi trả ra public UI.
     */
    public CustomerWarrantyLookupResponse lookupBySerialNumber(String serialNumber) {
        if (serialNumber == null || serialNumber.isBlank()) {
            throw new BadRequestException("Số serial không được để trống.");
        }
        String cleanSerial = serialNumber.trim();
        Instant now = Instant.now();

        List<Warranty> matchedWarranties;
        boolean replacementSerial = false;
        String originalSerialNumber = cleanSerial;
        String replacedInRequestCode = null;
        String displaySerialNumber = cleanSerial;
        Long replacementProductId = null;
        Long queriedSerialId = null;
        ProductSerial queriedSerial = null;

        List<Warranty> directWarranties = warranties.findBySerialNumber(cleanSerial);
        if (!directWarranties.isEmpty()) {
            Long targetOisId = directWarranties.get(0).getOrderItemSerialId();
            matchedWarranties = directWarranties.stream()
                    .filter(w -> Objects.equals(w.getOrderItemSerialId(), targetOisId))
                    .toList();
        } else {
            List<WarrantyPartSerial> replacementLinks = partSerials.findByReplacementSerialNumber(
                    cleanSerial, WarrantyPartStatus.INSTALLED);
            if (replacementLinks.isEmpty()) {
                return productSerials.findFirstBySerialNumberIgnoreCase(cleanSerial)
                        .map(this::buildNoWarrantyLookupResponse)
                        .orElseThrow(() -> new ResourceNotFoundException("Thiết bị với số serial", "serialNumber", cleanSerial));
            }

            WarrantyPartSerial wps = replacementLinks.get(0);
            queriedSerialId = wps.getProductSerialId();
            WarrantyPart part = parts.findById(wps.getWarrantyPartId())
                    .orElseThrow(() -> new ResourceNotFoundException("Bảo hành cho serial", "serialNumber", cleanSerial));
            WarrantyRequest req = requests.findById(part.getWarrantyRequestId())
                    .orElseThrow(() -> new ResourceNotFoundException("Bảo hành cho serial", "serialNumber", cleanSerial));
            Warranty originWarranty = warranties.findById(req.getWarrantyId())
                    .orElseThrow(() -> new ResourceNotFoundException("Bảo hành cho serial", "serialNumber", cleanSerial));

            replacementSerial = true;
            replacedInRequestCode = req.getRequestCode();

            ProductSerial replacementPs = productSerials.findById(wps.getProductSerialId()).orElse(null);
            if (replacementPs != null) {
                queriedSerial = replacementPs;
                displaySerialNumber = replacementPs.getSerialNumber();
                replacementProductId = replacementPs.getProductId();
            }

            matchedWarranties = originWarranty.getOrderItemSerialId() != null
                    ? warranties.findByOrderItemSerialId(originWarranty.getOrderItemSerialId())
                    : List.of(originWarranty);
            if (matchedWarranties.isEmpty()) {
                matchedWarranties = List.of(originWarranty);
            }
        }

        List<Warranty> sortedWarranties = sortWarrantiesByPriority(matchedWarranties, now);
        Warranty primary = sortedWarranties.get(0);

        OrderItemSerial ois = primary.getOrderItemSerialId() != null
                ? orderItemSerials.findById(primary.getOrderItemSerialId()).orElse(null)
                : null;
        OrderItem oi = (ois != null && ois.getOrderItemId() != null)
                ? orderItems.findById(ois.getOrderItemId()).orElse(null)
                : null;
        Order order = oi != null ? oi.getOrder() : null;

        if (ois != null && ois.getProductSerialId() != null) {
            if (!replacementSerial) {
                queriedSerialId = ois.getProductSerialId();
            }
            ProductSerial originPs = productSerials.findById(ois.getProductSerialId()).orElse(null);
            if (originPs != null) {
                originalSerialNumber = originPs.getSerialNumber();
                if (!replacementSerial) {
                    queriedSerial = originPs;
                    displaySerialNumber = originPs.getSerialNumber();
                }
            }
        }

        boolean retiredByExchange = queriedSerialId != null
                && requests.existsByDefectiveSerialIdAndStatus(queriedSerialId, WarrantyRequestStatus.COMPLETED);
        String currentActiveSerialNumber = displaySerialNumber;
        if (primary.getOrderItemSerialId() != null) {
            Long latestActiveId = requests.findCompletedExchangesByOrderItemSerialId(primary.getOrderItemSerialId()).stream()
                    .map(WarrantyRequest::getReplacementSerialId)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .orElse(null);
            if (latestActiveId != null) {
                ProductSerial activePs = productSerials.findById(latestActiveId).orElse(null);
                if (activePs != null && activePs.getSerialNumber() != null && !activePs.getSerialNumber().isBlank()) {
                    currentActiveSerialNumber = activePs.getSerialNumber();
                }
            }
        }

        Long productId = replacementProductId != null ? replacementProductId : (oi != null ? oi.getProductId() : null);
        DeviceSummary device = resolveDeviceSummary(productId);

        String orderCode = order != null ? order.getCode() : "";
        Instant purchaseDate = (order != null && order.getCreatedDate() != null)
                ? order.getCreatedDate()
                : primary.getStartDate();

        User customer = (order != null && order.getUserId() != null)
                ? users.findById(order.getUserId()).orElse(null)
                : null;
        String customerName = customer != null ? customer.getFullName() : "";
        String customerPhone = customer != null ? customer.getPhoneNumber() : "";

        boolean serialReturnedAndTerminated = WarrantyTerminationService.isReturnedAndTerminated(queriedSerial);

        Map<Long, WarrantyPolicy> policyMap = loadPolicyMap(sortedWarranties);
        List<CustomerWarrantyLookupResponse.PolicyItem> policyItems = sortedWarranties.stream()
                .map(w -> toPolicyItem(
                        w,
                        w.getWarrantyPolicyId() != null ? policyMap.get(w.getWarrantyPolicyId()) : null,
                        now,
                        serialReturnedAndTerminated
                ))
                .toList();

        CustomerWarrantyLookupResponse.PolicyItem primaryPolicy = policyItems.get(0);

        List<Long> allWarrantyIds = sortedWarranties.stream().map(Warranty::getId).toList();
        List<WarrantyRequest> reqList = allWarrantyIds.isEmpty()
                ? List.of()
                : requests.findByWarrantyIdInOrderByCreatedDateAsc(allWarrantyIds);

        List<CustomerWarrantyLookupResponse.TimelineItem> timeline = buildPublicTimeline(
                primary, purchaseDate, replacementSerial, originalSerialNumber, primaryPolicy, reqList, now,
                serialReturnedAndTerminated, displaySerialNumber, currentActiveSerialNumber);

        return new CustomerWarrantyLookupResponse(
                displaySerialNumber,
                replacementSerial,
                originalSerialNumber,
                replacedInRequestCode,
                productId,
                device.productName(),
                device.productCode(),
                device.productImageUrl(),
                device.brandName(),
                device.categoryName(),
                maskOrderCode(orderCode),
                maskCustomerName(customerName),
                maskPhoneNumber(customerPhone),
                purchaseDate,
                primary.getStartDate(),
                primary.getEndDate(),
                primaryPolicy.policyName(),
                primaryPolicy.durationDays(),
                primaryPolicy.active(),
                primaryPolicy.status(),
                primaryPolicy.remainingDays(),
                reqList.size(),
                policyItems,
                timeline,
                retiredByExchange,
                currentActiveSerialNumber
        );
    }

    private CustomerWarrantyLookupResponse buildNoWarrantyLookupResponse(ProductSerial ps) {
        OrderItemSerial ois = orderItemSerials.findFirstByProductSerialIdOrderByIdDesc(ps.getId()).orElse(null);
        OrderItem oi = (ois != null && ois.getOrderItemId() != null)
                ? orderItems.findById(ois.getOrderItemId()).orElse(null)
                : null;
        Order rawOrder = oi != null ? oi.getOrder() : null;
        Order order = (rawOrder != null && isDisplayableOrderStatus(rawOrder.getStatus())) ? rawOrder : null;

        Long productId = ps.getProductId() != null ? ps.getProductId() : (oi != null ? oi.getProductId() : null);
        DeviceSummary device = resolveDeviceSummary(productId);

        String orderCode = order != null && order.getCode() != null ? order.getCode() : "";
        Instant purchaseDate = order != null ? order.getCreatedDate() : null;
        User customer = (order != null && order.getUserId() != null)
                ? users.findById(order.getUserId()).orElse(null)
                : null;
        String customerName = customer != null && customer.getFullName() != null ? customer.getFullName() : "";
        String customerPhone = customer != null && customer.getPhoneNumber() != null ? customer.getPhoneNumber() : "";

        String sn = ps.getSerialNumber() != null ? ps.getSerialNumber() : "";
        return new CustomerWarrantyLookupResponse(
                sn,
                false,
                sn,
                null,
                productId,
                device.productName(),
                device.productCode(),
                device.productImageUrl(),
                device.brandName(),
                device.categoryName(),
                maskOrderCode(orderCode),
                maskCustomerName(customerName),
                maskPhoneNumber(customerPhone),
                purchaseDate,
                null,
                null,
                "Không có bảo hành được kích hoạt",
                0,
                false,
                "NO_WARRANTY",
                0L,
                0,
                List.of(),
                List.of()
        );
    }

    private boolean isDisplayableOrderStatus(OrderStatus status) {
        return status == null
                || (status != OrderStatus.CANCELLED && status != OrderStatus.REJECTED && status != OrderStatus.RETURNED);
    }

    private DeviceSummary resolveDeviceSummary(Long productId) {
        Product product = productId != null ? products.findById(productId).orElse(null) : null;
        String productName = product != null ? product.getName() : "Sản phẩm";
        String productCode = product != null && product.getCode() != null ? product.getCode() : "";
        String productImageUrl = product != null ? product.getImageUrl() : null;
        String brandName = (product != null && product.getBrandId() != null)
                ? brands.findById(product.getBrandId()).map(Brand::getName).orElse("")
                : "";
        String categoryName = resolveCategoryName(productId);
        return new DeviceSummary(productName, productCode, productImageUrl, brandName, categoryName);
    }

    private record DeviceSummary(
            String productName,
            String productCode,
            String productImageUrl,
            String brandName,
            String categoryName
    ) {}

    /**
     * Lấy danh sách bảo hành sản phẩm thuộc các đơn hàng của khách hàng đang đăng nhập.
     */
    public PageResponse<CustomerMyWarrantyResponse> getMyWarranties(
            Long customerId, String keyword, String status, Pageable pageable) {
        List<Warranty> customerWarranties = warranties.findAllByCustomerId(customerId);
        if (customerWarranties.isEmpty()) {
            return PageResponse.<CustomerMyWarrantyResponse>builder()
                    .content(List.of())
                    .pageNumber(pageable.getPageNumber())
                    .pageSize(pageable.getPageSize())
                    .totalElements(0)
                    .totalPages(0)
                    .first(true)
                    .last(true)
                    .empty(true)
                    .build();
        }

        Instant now = Instant.now();

        Set<Long> oisIds = customerWarranties.stream()
                .map(Warranty::getOrderItemSerialId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, OrderItemSerial> oisMap = oisIds.isEmpty() ? Map.of()
                : orderItemSerials.findAllById(oisIds).stream()
                        .collect(Collectors.toMap(OrderItemSerial::getId, Function.identity()));

        Set<Long> oiIds = oisMap.values().stream()
                .map(OrderItemSerial::getOrderItemId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, OrderItem> oiMap = oiIds.isEmpty() ? Map.of()
                : orderItems.findAllById(oiIds).stream()
                        .collect(Collectors.toMap(OrderItem::getId, Function.identity()));

        Set<Long> productIds = oiMap.values().stream()
                .map(OrderItem::getProductId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Product> productMap = productIds.isEmpty() ? Map.of()
                : products.findAllById(productIds).stream()
                        .collect(Collectors.toMap(Product::getId, Function.identity()));

        Set<Long> brandIds = productMap.values().stream()
                .map(Product::getBrandId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> brandNameMap = brandIds.isEmpty() ? Map.of()
                : brands.findAllById(brandIds).stream()
                        .collect(Collectors.toMap(Brand::getId, Brand::getName));

        Map<Long, String> categoryNameMap = loadCategoryNamesByProductIds(productIds);
        Map<Long, WarrantyPolicy> policyMap = loadPolicyMap(customerWarranties);

        Set<Long> warrantyIds = customerWarranties.stream().map(Warranty::getId).collect(Collectors.toSet());
        List<WarrantyRequest> allRequests = requests.findByWarrantyIdInOrderByCreatedDateAsc(warrantyIds);
        Map<Long, List<WarrantyRequest>> requestsByWarrantyId = allRequests.stream()
                .collect(Collectors.groupingBy(WarrantyRequest::getWarrantyId));

        // Gom các request theo orderItemSerialId để suy ra serial thay thế mới nhất cho mọi policy dùng chung thiết bị
        Map<Long, List<WarrantyRequest>> requestsByOisId = new HashMap<>();
        for (Warranty w : customerWarranties) {
            if (w.getOrderItemSerialId() != null) {
                List<WarrantyRequest> wReqs = requestsByWarrantyId.get(w.getId());
                if (wReqs != null && !wReqs.isEmpty()) {
                    requestsByOisId.computeIfAbsent(w.getOrderItemSerialId(), k -> new ArrayList<>()).addAll(wReqs);
                }
            }
        }

        List<Long> allRequestIds = allRequests.stream().map(WarrantyRequest::getId).toList();
        List<WarrantyPart> allParts = allRequestIds.isEmpty() ? List.of() : parts.findByWarrantyRequestIdIn(allRequestIds);
        Map<Long, List<WarrantyPart>> partsByRequestId = allParts.stream()
                .collect(Collectors.groupingBy(WarrantyPart::getWarrantyRequestId));

        List<Long> allPartIds = allParts.stream().map(WarrantyPart::getId).toList();
        List<WarrantyPartSerial> allPartSerials = allPartIds.isEmpty() ? List.of()
                : partSerials.findByWarrantyPartIdIn(allPartIds);
        Map<Long, List<WarrantyPartSerial>> partSerialsByPartId = allPartSerials.stream()
                .collect(Collectors.groupingBy(WarrantyPartSerial::getWarrantyPartId));

        Set<Long> serialIds = new HashSet<>();
        oisMap.values().stream().map(OrderItemSerial::getProductSerialId).filter(Objects::nonNull).forEach(serialIds::add);
        allPartSerials.stream().map(WarrantyPartSerial::getProductSerialId).filter(Objects::nonNull).forEach(serialIds::add);
        Map<Long, ProductSerial> serialMap = serialIds.isEmpty() ? Map.of()
                : productSerials.findAllById(serialIds).stream()
                        .collect(Collectors.toMap(ProductSerial::getId, Function.identity()));

        List<CustomerMyWarrantyResponse> mapped = customerWarranties.stream()
                .map(w -> {
                    OrderItemSerial ois = w.getOrderItemSerialId() != null ? oisMap.get(w.getOrderItemSerialId()) : null;
                    OrderItem oi = (ois != null && ois.getOrderItemId() != null) ? oiMap.get(ois.getOrderItemId()) : null;
                    Order order = oi != null ? oi.getOrder() : null;

                    Long productId = oi != null ? oi.getProductId() : null;
                    Product product = productId != null ? productMap.get(productId) : null;
                    ProductSerial originPs = (ois != null && ois.getProductSerialId() != null)
                            ? serialMap.get(ois.getProductSerialId())
                            : null;
                    String originSerial = originPs != null ? originPs.getSerialNumber() : "";
                    ProductSerial currentPs = resolveLatestReplacementProductSerial(
                            requestsByOisId.getOrDefault(w.getOrderItemSerialId(), List.of()),
                            partsByRequestId,
                            partSerialsByPartId,
                            serialMap,
                            productId,
                            originPs
                    );
                    String currentSerial = (currentPs != null && currentPs.getSerialNumber() != null && !currentPs.getSerialNumber().isBlank())
                            ? currentPs.getSerialNumber()
                            : originSerial;
                    boolean effectiveSerialInactive = WarrantyTerminationService.isReturnedAndTerminated(currentPs);

                    WarrantyPolicy wp = w.getWarrantyPolicyId() != null ? policyMap.get(w.getWarrantyPolicyId()) : null;
                    String policyName = wp != null ? wp.getName() : "Chính sách tiêu chuẩn";
                    int durationDays = wp != null ? wp.getDurationDays() : 365;

                    String statusStr = effectiveSerialInactive ? "VOIDED" : resolveStatus(w, now);
                    boolean active = !effectiveSerialInactive && isActive(w, now);
                    long remainingDays = active ? Duration.between(now, w.getEndDate()).toDays() : 0L;
                    long reqCount = requestsByWarrantyId.getOrDefault(w.getId(), List.of()).size();

                    return new CustomerMyWarrantyResponse(
                            w.getId(),
                            order != null ? order.getId() : null,
                            order != null ? order.getCode() : "",
                            order != null && order.getCreatedDate() != null ? order.getCreatedDate() : w.getStartDate(),
                            originSerial,
                            currentSerial,
                            productId,
                            product != null ? product.getName() : "Sản phẩm bảo hành",
                            product != null && product.getCode() != null ? product.getCode() : "",
                            product != null ? product.getImageUrl() : null,
                            product != null && product.getBrandId() != null
                                    ? brandNameMap.getOrDefault(product.getBrandId(), "")
                                    : "",
                            productId != null ? categoryNameMap.getOrDefault(productId, "") : "",
                            w.getWarrantyPolicyId(),
                            policyName,
                            durationDays,
                            w.getStartDate(),
                            w.getEndDate(),
                            active,
                            statusStr,
                            remainingDays,
                            reqCount
                    );
                })
                .filter(item -> matchesStatusFilter(item.status(), status))
                .filter(item -> matchesKeywordFilter(item, keyword))
                .sorted(Comparator
                        .comparing(CustomerMyWarrantyResponse::active).reversed()
                        .thenComparing(CustomerMyWarrantyResponse::endDate, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(CustomerMyWarrantyResponse::warrantyId, Comparator.reverseOrder()))
                .toList();

        int totalElements = mapped.size();
        int page = pageable.getPageNumber();
        int size = pageable.getPageSize();
        int fromIndex = Math.min(page * size, totalElements);
        int toIndex = Math.min(fromIndex + size, totalElements);
        List<CustomerMyWarrantyResponse> content = mapped.subList(fromIndex, toIndex);
        int totalPages = size > 0 ? (int) Math.ceil((double) totalElements / size) : 0;

        return PageResponse.<CustomerMyWarrantyResponse>builder()
                .content(content)
                .pageNumber(page)
                .pageSize(size)
                .totalElements(totalElements)
                .totalPages(totalPages)
                .first(page == 0)
                .last(totalPages == 0 || page >= totalPages - 1)
                .empty(content.isEmpty())
                .build();
    }

    static String resolveStatus(Warranty w, Instant now) {
        if (!w.isStatus()) {
            return "VOIDED";
        }
        if (w.getEndDate() == null || !now.isBefore(w.getEndDate())) {
            return "EXPIRED";
        }
        if (w.getEndDate().isBefore(now.plus(30, ChronoUnit.DAYS))) {
            return "EXPIRING_SOON";
        }
        return "ACTIVE";
    }

    static boolean isActive(Warranty w, Instant now) {
        return w.isStatus() && w.getEndDate() != null && now.isBefore(w.getEndDate());
    }

    static String maskCustomerName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "";
        }
        String[] words = fullName.trim().split("\\s+");
        if (words.length >= 3) {
            return words[0] + " *** " + words[words.length - 1];
        }
        if (words.length == 2) {
            return words[0].substring(0, 1) + "*** " + words[1];
        }
        String single = words[0];
        return single.substring(0, Math.min(2, single.length())) + "***";
    }

    static String maskPhoneNumber(String phone) {
        if (phone == null || phone.isBlank()) {
            return "";
        }
        String clean = phone.trim();
        int len = clean.length();
        if (len >= 7) {
            return clean.substring(0, 3) + "*".repeat(len - 6) + clean.substring(len - 3);
        }
        if (len >= 4) {
            return clean.substring(0, 2) + "***";
        }
        return "***";
    }

    static String maskOrderCode(String code) {
        if (code == null || code.isBlank()) {
            return "";
        }
        String clean = code.trim();
        if (clean.length() > 6) {
            return clean.substring(0, 4) + "***" + clean.substring(clean.length() - 3);
        }
        return clean.substring(0, Math.min(2, clean.length())) + "***";
    }

    private List<Warranty> sortWarrantiesByPriority(List<Warranty> list, Instant now) {
        return list.stream()
                .sorted(Comparator
                        .comparing((Warranty w) -> isActive(w, now)).reversed()
                        .thenComparing(Warranty::isStatus, Comparator.reverseOrder())
                        .thenComparing(Warranty::getEndDate, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(Warranty::getId, Comparator.reverseOrder()))
                .toList();
    }

    private Map<Long, WarrantyPolicy> loadPolicyMap(Collection<Warranty> list) {
        Set<Long> policyIds = list.stream()
                .map(Warranty::getWarrantyPolicyId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (policyIds.isEmpty()) {
            return Map.of();
        }
        return policies.findAllById(policyIds).stream()
                .collect(Collectors.toMap(WarrantyPolicy::getId, Function.identity()));
    }

    private CustomerWarrantyLookupResponse.PolicyItem toPolicyItem(
            Warranty w, WarrantyPolicy wp, Instant now, boolean serialReturnedAndTerminated) {
        String policyName = wp != null ? wp.getName() : "Chính sách tiêu chuẩn";
        String policyDescription = wp != null ? wp.getDescription() : null;
        int durationDays = wp != null ? wp.getDurationDays() : 365;
        boolean active = !serialReturnedAndTerminated && isActive(w, now);
        String statusStr = serialReturnedAndTerminated ? "VOIDED" : resolveStatus(w, now);
        long remainingDays = active ? Duration.between(now, w.getEndDate()).toDays() : 0L;

        return new CustomerWarrantyLookupResponse.PolicyItem(
                w.getId(),
                w.getWarrantyPolicyId(),
                policyName,
                policyDescription,
                durationDays,
                w.getStartDate(),
                w.getEndDate(),
                active,
                statusStr,
                remainingDays
        );
    }

    private List<CustomerWarrantyLookupResponse.TimelineItem> buildPublicTimeline(
            Warranty primary,
            Instant purchaseDate,
            boolean replacementSerial,
            String originalSerialNumber,
            CustomerWarrantyLookupResponse.PolicyItem primaryPolicy,
            List<WarrantyRequest> reqList,
            Instant now,
            boolean serialReturnedAndTerminated,
            String displaySerialNumber,
            String currentActiveSerialNumber
    ) {
        List<CustomerWarrantyLookupResponse.TimelineItem> timeline = new ArrayList<>();
        String saleDesc = "Kích hoạt bảo hành chính hãng theo chính sách \"" + primaryPolicy.policyName()
                + "\" (" + primaryPolicy.durationDays() + " ngày).";
        if (replacementSerial && originalSerialNumber != null && !originalSerialNumber.isBlank()) {
            saleDesc += " Kế thừa bảo hành từ serial gốc " + originalSerialNumber + ".";
        }

        timeline.add(new CustomerWarrantyLookupResponse.TimelineItem(
                "evt-sale-" + primary.getId(),
                primary.getStartDate() != null ? primary.getStartDate() : purchaseDate,
                "Kích hoạt bảo hành điện tử",
                saleDesc,
                "Hệ thống bảo hành",
                "SALE",
                "blue"
        ));

        for (WarrantyRequest r : reqList) {
            timeline.add(new CustomerWarrantyLookupResponse.TimelineItem(
                    "evt-intake-" + r.getId(),
                    r.getCreatedDate(),
                    "Tiếp nhận yêu cầu bảo hành (" + r.getRequestCode() + ")",
                    "Tình trạng tiếp nhận: " + (r.getIssueDescription() != null ? r.getIssueDescription() : "Theo biên bản tiếp nhận"),
                    "Trung tâm tiếp nhận",
                    "INTAKE",
                    "amber"
            ));

            if (r.getStatus() == WarrantyRequestStatus.IN_PROGRESS) {
                timeline.add(new CustomerWarrantyLookupResponse.TimelineItem(
                        "evt-insp-" + r.getId(),
                        r.getLastModifiedDate() != null ? r.getLastModifiedDate() : r.getCreatedDate(),
                        "Đang kiểm tra & xử lý kỹ thuật",
                        "Thiết bị đang được kỹ thuật viên kiểm tra và xử lý.",
                        "Bộ phận kỹ thuật",
                        "INSPECTION",
                        "purple"
                ));
            }

            if (r.getSolution() != null && !r.getSolution().isBlank()) {
                boolean isRejected = r.getStatus() == WarrantyRequestStatus.REJECTED;
                timeline.add(new CustomerWarrantyLookupResponse.TimelineItem(
                        "evt-sol-" + r.getId(),
                        r.getCompletedAt() != null ? r.getCompletedAt()
                                : (r.getLastModifiedDate() != null ? r.getLastModifiedDate() : r.getCreatedDate()),
                        isRejected ? "Kết quả giám định & từ chối bảo hành" : "Hoàn tất xử lý kỹ thuật",
                        r.getSolution(),
                        "Bộ phận kỹ thuật",
                        isRejected ? "REJECTED" : "REPAIR",
                        isRejected ? "red" : "emerald"
                ));
            }

            if (r.getStatus() == WarrantyRequestStatus.COMPLETED
                    && r.getResolutionType() == WarrantyResolutionType.EXCHANGE_1_1
                    && r.getDefectiveSerialId() != null
                    && r.getReplacementSerialId() != null) {
                String defSn = productSerials.findById(r.getDefectiveSerialId())
                        .map(ProductSerial::getSerialNumber).orElse("#" + r.getDefectiveSerialId());
                String repSn = productSerials.findById(r.getReplacementSerialId())
                        .map(ProductSerial::getSerialNumber).orElse("#" + r.getReplacementSerialId());
                timeline.add(new CustomerWarrantyLookupResponse.TimelineItem(
                        "evt-exch-" + r.getId(),
                        r.getExchangedAt() != null ? r.getExchangedAt()
                                : (r.getCompletedAt() != null ? r.getCompletedAt() : r.getLastModifiedDate()),
                        "Đổi mới 1:1 do lỗi nhà cung cấp (" + r.getRequestCode() + ")",
                        "Thu hồi serial " + defSn + ", cấp mới serial " + repSn + " (kế thừa bảo hành gốc).",
                        "Trung tâm kỹ thuật & Kho",
                        "PARTS",
                        "cyan"
                ));
            }

            if (r.getStatus() == WarrantyRequestStatus.COMPLETED) {
                timeline.add(new CustomerWarrantyLookupResponse.TimelineItem(
                        "evt-comp-" + r.getId(),
                        r.getCompletedAt() != null ? r.getCompletedAt() : r.getLastModifiedDate(),
                        "Hoàn tất bảo hành & bàn giao thiết bị",
                        "Phiếu bảo hành " + r.getRequestCode() + " đã hoàn tất.",
                        "Dịch vụ khách hàng",
                        "COMPLETE",
                        "green"
                ));
            }
        }

        if (serialReturnedAndTerminated && primary.isStatus()) {
            String inheritedSuffix = (currentActiveSerialNumber != null
                    && !currentActiveSerialNumber.isBlank()
                    && !currentActiveSerialNumber.equalsIgnoreCase(displaySerialNumber))
                    ? " Hiệu lực bảo hành đang được kế thừa trên serial " + currentActiveSerialNumber + "."
                    : "";
            timeline.add(new CustomerWarrantyLookupResponse.TimelineItem(
                    "evt-returned-ncc-" + primary.getId(),
                    primary.getLastModifiedDate() != null ? primary.getLastModifiedDate() : now,
                    "Chấm dứt bảo hành trên serial đã hoàn trả NCC",
                    "Serial " + displaySerialNumber + " đã hoàn trả nhà cung cấp và kết thúc vòng đời." + inheritedSuffix,
                    "Hệ thống bảo hành",
                    "VOIDED",
                    "gray"
            ));
        } else if (!primary.isStatus()) {
            timeline.add(new CustomerWarrantyLookupResponse.TimelineItem(
                    "evt-voided-" + primary.getId(),
                    primary.getLastModifiedDate() != null ? primary.getLastModifiedDate() : now,
                    "Hủy hiệu lực bảo hành",
                    "Gói bảo hành của thiết bị đã bị thu hồi hoặc chấm dứt hiệu lực.",
                    "Hệ thống bảo hành",
                    "VOIDED",
                    "gray"
            ));
        } else if (primary.getEndDate() != null && !now.isBefore(primary.getEndDate())) {
            timeline.add(new CustomerWarrantyLookupResponse.TimelineItem(
                    "evt-expired-" + primary.getId(),
                    primary.getEndDate(),
                    "Hết thời hạn bảo hành",
                    "Thời hạn bảo hành chính hãng theo chính sách \"" + primaryPolicy.policyName() + "\" đã kết thúc.",
                    "Hệ thống bảo hành",
                    "EXPIRED",
                    "red"
            ));
        }
        return timeline;
    }

    private String resolveCategoryName(Long productId) {
        if (productId == null) {
            return "";
        }
        return loadCategoryNamesByProductIds(List.of(productId)).getOrDefault(productId, "");
    }

    private Map<Long, String> loadCategoryNamesByProductIds(Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        List<ProductCategory> links = productCategories.findByProductIdIn(productIds);
        if (links.isEmpty()) {
            return Map.of();
        }
        Map<Long, Long> categoryIdByProductId = new HashMap<>();
        for (ProductCategory pc : links) {
            if (pc.isPrimary() || !categoryIdByProductId.containsKey(pc.getProductId())) {
                categoryIdByProductId.put(pc.getProductId(), pc.getCategoryId());
            }
        }
        Set<Long> categoryIds = new HashSet<>(categoryIdByProductId.values());
        Map<Long, String> catNames = categories.findAllById(categoryIds).stream()
                .collect(Collectors.toMap(Category::getId, Category::getName));

        Map<Long, String> result = new HashMap<>();
        categoryIdByProductId.forEach((pId, cId) -> result.put(pId, catNames.getOrDefault(cId, "")));
        return result;
    }

    private ProductSerial resolveLatestReplacementProductSerial(
            List<WarrantyRequest> deviceRequests,
            Map<Long, List<WarrantyPart>> partsByRequestId,
            Map<Long, List<WarrantyPartSerial>> partSerialsByPartId,
            Map<Long, ProductSerial> serialMap,
            Long productId,
            ProductSerial fallbackSerial
    ) {
        if (deviceRequests == null || deviceRequests.isEmpty()) {
            return fallbackSerial;
        }
        List<WarrantyRequest> sortedDesc = deviceRequests.stream()
                .sorted(Comparator
                        .comparing(WarrantyRequest::getCompletedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(WarrantyRequest::getId, Comparator.reverseOrder()))
                .toList();

        for (WarrantyRequest req : sortedDesc) {
            for (WarrantyPart part : partsByRequestId.getOrDefault(req.getId(), List.of())) {
                if (part.getStatus() == WarrantyPartStatus.INSTALLED
                        && (part.getType() == WarrantyPartType.WARRANTY || part.getType() == WarrantyPartType.UPGRADE)
                        && Objects.equals(part.getProductId(), productId)) {
                    for (WarrantyPartSerial link : partSerialsByPartId.getOrDefault(part.getId(), List.of())) {
                        ProductSerial ps = serialMap.get(link.getProductSerialId());
                        if (ps != null && ps.getSerialNumber() != null && !ps.getSerialNumber().isBlank()) {
                            return ps;
                        }
                    }
                }
            }
        }
        return fallbackSerial;
    }

    private boolean matchesStatusFilter(String actualStatus, String statusFilter) {
        if (statusFilter == null || statusFilter.isBlank() || "ALL".equalsIgnoreCase(statusFilter.trim())) {
            return true;
        }
        return statusFilter.trim().equalsIgnoreCase(actualStatus);
    }

    private boolean matchesKeywordFilter(CustomerMyWarrantyResponse item, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return true;
        }
        String kw = keyword.trim().toLowerCase();
        return containsIgnoreCase(item.serialNumber(), kw)
                || containsIgnoreCase(item.currentSerialNumber(), kw)
                || containsIgnoreCase(item.productName(), kw)
                || containsIgnoreCase(item.productCode(), kw)
                || containsIgnoreCase(item.orderCode(), kw)
                || containsIgnoreCase(item.policyName(), kw);
    }

    private boolean containsIgnoreCase(String value, String kwLower) {
        return value != null && value.toLowerCase().contains(kwLower);
    }
}
