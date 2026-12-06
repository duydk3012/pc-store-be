package com.datn.pc_store.modules.delivery.service;

import com.datn.pc_store.common.dto.PageResponse;
import com.datn.pc_store.common.exception.BadRequestException;
import com.datn.pc_store.common.exception.DuplicateResourceException;
import com.datn.pc_store.common.exception.ResourceNotFoundException;
import com.datn.pc_store.common.util.PaginationUtils;
import com.datn.pc_store.common.util.SecurityUtils;
import com.datn.pc_store.modules.delivery.dto.DeliveryMetadataUpdateRequest;
import com.datn.pc_store.modules.delivery.dto.DeliveryCreateRequest;
import com.datn.pc_store.modules.delivery.dto.DeliveryResponse;
import com.datn.pc_store.modules.delivery.entity.Delivery;
import com.datn.pc_store.modules.delivery.enums.DeliveryResourceType;
import com.datn.pc_store.modules.delivery.enums.DeliveryStatus;
import com.datn.pc_store.modules.delivery.handler.DeliveryResourceHandler;
import com.datn.pc_store.modules.delivery.handler.DeliveryResourceHandlerFactory;
import com.datn.pc_store.modules.delivery.repository.DeliveryRepository;
import com.datn.pc_store.modules.systemlog.dto.SystemLogCreateCommand;
import com.datn.pc_store.modules.systemlog.enums.SystemLogAction;
import com.datn.pc_store.modules.systemlog.enums.SystemLogModule;
import com.datn.pc_store.modules.systemlog.event.SystemLogPublisher;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DeliveryService {
    private static final List<String> SORTABLE_FIELDS = List.of(
            "id", "resourceType", "resourceId", "trackingCode", "carrierName", "shippingFee", "status",
            "createdDate", "lastModifiedDate"
    );

    private final DeliveryRepository deliveryRepository;
    private final DeliveryResourceHandlerFactory handlerFactory;
    private final SystemLogPublisher systemLogPublisher;

    @Transactional
    public DeliveryResponse create(DeliveryCreateRequest request, Long currentUserId) {
        DeliveryResourceType resourceType = request.resourceType();
        Long resourceId = request.resourceId();
        DeliveryResourceHandler handler = handlerFactory.get(resourceType);
        handler.startDelivery(resourceId);

        if (deliveryRepository.existsByResourceTypeAndResourceId(resourceType, resourceId)) {
            throw new DuplicateResourceException("Chứng từ này đã có vận đơn.");
        }

        Delivery delivery = Delivery.builder()
                .resourceType(resourceType)
                .resourceId(resourceId)
                .carrierName(clean(request.carrierName()))
                .trackingCode(clean(request.trackingCode()))
                .shippingFee(request.shippingFee() == null ? 0 : request.shippingFee())
                .status(DeliveryStatus.PICKED_UP)
                .build();
        delivery.setCreatedBy(currentUserId);
        delivery.setLastModifiedBy(currentUserId);
        Delivery saved = deliveryRepository.saveAndFlush(delivery);
        String resourceCode = handler.getResourceCode(resourceId);
        if (systemLogPublisher != null) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.DELIVERY)
                    .action(SystemLogAction.CREATE)
                    .resourceType("DELIVERY")
                    .resourceId(saved.getId())
                    .resourceCode(saved.getTrackingCode() != null ? saved.getTrackingCode() : resourceCode)
                    .description("Lập vận đơn cho " + resourceType + " " + (resourceCode != null ? resourceCode : ("#" + resourceId)))
                    .detailMap(SystemLogPublisher.details(
                            "resourceType", resourceType.name(),
                            "resourceId", resourceId,
                            "resourceCode", resourceCode,
                            "carrierName", saved.getCarrierName(),
                            "trackingCode", saved.getTrackingCode(),
                            "shippingFee", saved.getShippingFee()
                    ))
                    .build());
        }
        return toResponse(saved, resourceCode);
    }

    @Transactional(readOnly = true)
    public PageResponse<DeliveryResponse> getAll(
            DeliveryResourceType resourceType,
            DeliveryStatus status,
            String carrierName,
            String keyword,
            Instant fromDate,
            Instant toDate,
            Pageable pageable
    ) {
        PaginationUtils.validateDateRange(fromDate, toDate);
        PaginationUtils.validateSort(pageable, SORTABLE_FIELDS);
        Specification<Delivery> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (resourceType != null) predicates.add(cb.equal(root.get("resourceType"), resourceType));
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (carrierName != null && !carrierName.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("carrierName")), contains(carrierName)));
            }
            if (fromDate != null) predicates.add(cb.greaterThanOrEqualTo(root.get("createdDate"), fromDate));
            if (toDate != null) predicates.add(cb.lessThanOrEqualTo(root.get("createdDate"), toDate));
            if (keyword != null && !keyword.isBlank()) {
                String pattern = contains(keyword);
                List<Predicate> matches = new ArrayList<>();
                matches.add(cb.like(cb.lower(root.get("trackingCode")), pattern));
                matches.add(cb.like(cb.lower(root.get("carrierName")), pattern));

                Subquery<Long> orderMatch = query.subquery(Long.class);
                Root<com.datn.pc_store.modules.order.entity.Order> order = orderMatch.from(com.datn.pc_store.modules.order.entity.Order.class);
                orderMatch.select(order.get("id")).where(
                        cb.equal(order.get("id"), root.get("resourceId")),
                        cb.equal(root.get("resourceType"), DeliveryResourceType.ORDER),
                        cb.like(cb.lower(order.get("code")), pattern)
                );
                matches.add(cb.exists(orderMatch));

                Subquery<Long> returnMatch = query.subquery(Long.class);
                Root<com.datn.pc_store.modules.purchasereturn.entity.PurchaseReturn> purchaseReturn =
                        returnMatch.from(com.datn.pc_store.modules.purchasereturn.entity.PurchaseReturn.class);
                returnMatch.select(purchaseReturn.get("id")).where(
                        cb.equal(purchaseReturn.get("id"), root.get("resourceId")),
                        cb.equal(root.get("resourceType"), DeliveryResourceType.PURCHASE_RETURN),
                        cb.like(cb.lower(purchaseReturn.get("code")), pattern)
                );
                matches.add(cb.exists(returnMatch));
                predicates.add(cb.or(matches.toArray(Predicate[]::new)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<Delivery> deliveryPage = deliveryRepository.findAll(spec, pageable);
        Map<DeliveryResourceType, Map<Long, String>> resourceCodesByType = new EnumMap<>(DeliveryResourceType.class);
        deliveryPage.getContent().stream()
                .collect(Collectors.groupingBy(
                        Delivery::getResourceType,
                        () -> new EnumMap<>(DeliveryResourceType.class),
                        Collectors.mapping(Delivery::getResourceId, Collectors.toSet())))
                .forEach((type, ids) -> resourceCodesByType.put(type, handlerFactory.get(type).getResourceCodes(ids)));

        Page<DeliveryResponse> result = deliveryPage.map(delivery -> {
            Map<Long, String> codes = resourceCodesByType.get(delivery.getResourceType());
            String resourceCode = codes != null
                    ? codes.get(delivery.getResourceId())
                    : handlerFactory.get(delivery.getResourceType()).getResourceCode(delivery.getResourceId());
            return toResponse(delivery, resourceCode);
        });
        return PageResponse.of(result);
    }

    @Transactional(readOnly = true)
    public DeliveryResponse getById(Long id) {
        return toResponse(findDelivery(id));
    }

    @Transactional(readOnly = true)
    public DeliveryResponse getByResource(DeliveryResourceType resourceType, Long resourceId) {
        Delivery delivery = deliveryRepository.findFirstByResourceTypeAndResourceIdOrderByIdDesc(resourceType, resourceId)
                .orElseThrow(() -> new ResourceNotFoundException("Vận đơn", "resourceId", resourceId));
        return toResponse(delivery);
    }

    @Transactional
    public DeliveryResponse updateMetadata(Long id, DeliveryMetadataUpdateRequest request, Long currentUserId) {
        Delivery delivery = deliveryRepository.findForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vận đơn", "id", id));
        if (isTerminal(delivery.getStatus())) {
            throw new BadRequestException("Không thể sửa thông tin vận đơn đã kết thúc.");
        }
        if (request.getTrackingCode() != null) delivery.setTrackingCode(clean(request.getTrackingCode()));
        if (request.getCarrierName() != null) delivery.setCarrierName(clean(request.getCarrierName()));
        if (request.getShippingFee() != null) delivery.setShippingFee(request.getShippingFee());
        delivery.setLastModifiedBy(currentUserId);
        Delivery saved = deliveryRepository.saveAndFlush(delivery);
        if (systemLogPublisher != null) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.DELIVERY)
                    .action(SystemLogAction.UPDATE)
                    .resourceType("DELIVERY")
                    .resourceId(saved.getId())
                    .resourceCode(saved.getTrackingCode())
                    .description("Cập nhật thông tin vận đơn #" + saved.getId())
                    .detailMap(SystemLogPublisher.details(
                            "carrierName", saved.getCarrierName(),
                            "trackingCode", saved.getTrackingCode(),
                            "shippingFee", saved.getShippingFee()
                    ))
                    .build());
        }
        return toResponse(saved);
    }

    @Transactional
    public DeliveryResponse updateStatus(Long id, DeliveryStatus target, Long currentUserId) {
        Delivery delivery = deliveryRepository.findForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vận đơn", "id", id));
        if (SecurityUtils.hasRole("STAFF_SALES") && !SecurityUtils.hasRole("ADMIN")
                && delivery.getResourceType() != DeliveryResourceType.ORDER) {
            throw new AccessDeniedException("Nhân viên bán hàng chỉ được cập nhật trạng thái vận đơn của đơn bán hàng (ORDER).");
        }
        DeliveryStatus current = delivery.getStatus();
        if (current == target) return toResponse(delivery);
        validateTransition(current, target);

        delivery.setStatus(target);
        delivery.setLastModifiedBy(currentUserId);
        if (isTerminal(target)) {
            handlerFactory.get(delivery.getResourceType()).onTerminalStatus(delivery.getResourceId(), target);
        }
        Delivery saved = deliveryRepository.saveAndFlush(delivery);
        if (systemLogPublisher != null) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.DELIVERY)
                    .action(SystemLogAction.UPDATE_STATUS)
                    .resourceType("DELIVERY")
                    .resourceId(saved.getId())
                    .resourceCode(saved.getTrackingCode())
                    .description("Chuyển trạng thái vận đơn #" + saved.getId() + " từ " + current + " sang " + target)
                    .detailMap(SystemLogPublisher.details(
                            "oldStatus", current.name(),
                            "newStatus", target.name(),
                            "resourceType", saved.getResourceType() != null ? saved.getResourceType().name() : null,
                            "resourceId", saved.getResourceId()
                    ))
                    .build());
        }
        return toResponse(saved);
    }

    @Transactional
    public void completeByResourceConfirmation(DeliveryResourceType resourceType, Long resourceId, Long currentUserId) {
        Delivery delivery = deliveryRepository.findFirstByResourceTypeAndResourceIdOrderByIdDesc(resourceType, resourceId)
                .orElseThrow(() -> new ResourceNotFoundException("Vận đơn", "resourceId", resourceId));
        Delivery locked = deliveryRepository.findForUpdate(delivery.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Vận đơn", "id", delivery.getId()));

        DeliveryStatus current = locked.getStatus();
        if (current == DeliveryStatus.RETURNED) {
            throw new BadRequestException("Vận đơn đã hoàn trả, không thể xác nhận giao hàng thành công.");
        }

        locked.setStatus(DeliveryStatus.DELIVERED);
        locked.setLastModifiedBy(currentUserId);
        handlerFactory.get(locked.getResourceType()).onTerminalStatus(locked.getResourceId(), DeliveryStatus.DELIVERED);
        Delivery saved = deliveryRepository.saveAndFlush(locked);
        if (current != DeliveryStatus.DELIVERED && systemLogPublisher != null) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.DELIVERY)
                    .action(SystemLogAction.UPDATE_STATUS)
                    .resourceType("DELIVERY")
                    .resourceId(saved.getId())
                    .resourceCode(saved.getTrackingCode())
                    .description("Khách hàng xác nhận nhận hàng: chuyển vận đơn #" + saved.getId() + " từ " + current + " sang DELIVERED")
                    .detailMap(SystemLogPublisher.details(
                            "oldStatus", current.name(),
                            "newStatus", DeliveryStatus.DELIVERED.name(),
                            "resourceType", saved.getResourceType() != null ? saved.getResourceType().name() : null,
                            "resourceId", saved.getResourceId()
                    ))
                    .build());
        }
    }

    @Transactional(readOnly = true)
    public boolean existsForResource(DeliveryResourceType resourceType, Long resourceId) {
        return deliveryRepository.existsByResourceTypeAndResourceId(resourceType, resourceId);
    }

    private Delivery findDelivery(Long id) {
        return deliveryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vận đơn", "id", id));
    }

    private DeliveryResponse toResponse(Delivery delivery) {
        String resourceCode = handlerFactory.get(delivery.getResourceType()).getResourceCode(delivery.getResourceId());
        return toResponse(delivery, resourceCode);
    }

    private DeliveryResponse toResponse(Delivery delivery, String resourceCode) {
        return DeliveryResponse.builder()
                .id(delivery.getId())
                .resourceType(delivery.getResourceType())
                .resourceId(delivery.getResourceId())
                .resourceCode(resourceCode)
                .trackingCode(delivery.getTrackingCode())
                .carrierName(delivery.getCarrierName())
                .shippingFee(delivery.getShippingFee())
                .status(delivery.getStatus())
                .createdBy(delivery.getCreatedBy())
                .createdDate(delivery.getCreatedDate())
                .lastModifiedBy(delivery.getLastModifiedBy())
                .lastModifiedDate(delivery.getLastModifiedDate())
                .build();
    }

    private void validateTransition(DeliveryStatus current, DeliveryStatus target) {
        boolean allowed = switch (current) {
            case PICKED_UP -> target == DeliveryStatus.IN_TRANSIT || target == DeliveryStatus.RETURNED;
            case IN_TRANSIT -> target == DeliveryStatus.DELIVERED || target == DeliveryStatus.RETURNED;
            case DELIVERED, RETURNED -> false;
        };
        if (!allowed) {
            throw new BadRequestException("Không thể chuyển vận đơn từ " + current + " sang " + target + ".");
        }
    }

    private boolean isTerminal(DeliveryStatus status) {
        return status == DeliveryStatus.DELIVERED || status == DeliveryStatus.RETURNED;
    }

    private String contains(String value) {
        return "%" + value.trim().toLowerCase() + "%";
    }

    private String clean(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
