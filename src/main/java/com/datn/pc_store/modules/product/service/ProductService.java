package com.datn.pc_store.modules.product.service;

import com.datn.pc_store.common.dto.PageResponse;
import com.datn.pc_store.common.exception.*;
import com.datn.pc_store.common.util.PaginationUtils;
import com.datn.pc_store.common.util.SlugUtils;
import com.datn.pc_store.modules.brand.repository.BrandRepository;
import com.datn.pc_store.modules.category.repository.CategoryRepository;
import com.datn.pc_store.modules.product.dto.*;
import com.datn.pc_store.modules.product.entity.*;
import com.datn.pc_store.modules.product.enums.*;
import com.datn.pc_store.modules.product.mapper.ProductMapper;
import com.datn.pc_store.modules.product.repository.*;
import com.datn.pc_store.modules.systemlog.dto.SystemLogCreateCommand;
import com.datn.pc_store.modules.systemlog.enums.SystemLogAction;
import com.datn.pc_store.modules.systemlog.enums.SystemLogModule;
import com.datn.pc_store.modules.systemlog.event.SystemLogPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService {
    private static final Set<String> SORTABLE_FIELDS = Set.of(
            "id", "name", "code", "slug", "price", "productType", "status", "brandId",
            "createdDate", "createdBy", "lastModifiedDate", "lastModifiedBy"
    );

    private final ProductRepository productRepository;
    private final ProductCategoryRepository productCategoryRepository;
    private final BuildingPcRepository buildingPcRepository;
    private final BrandRepository brandRepository;
    private final CategoryRepository categoryRepository;
    private final ProductMapper productMapper;
    private final ProductStockService productStockService;
    private final SystemLogPublisher systemLogPublisher;

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> getAllProducts(String keyword, ProductStatus status, ProductType productType,
                                                        Long brandId, Long categoryId, boolean publicOnly, Pageable pageable) {
        PaginationUtils.validateSort(pageable, SORTABLE_FIELDS);
        var page = productRepository.searchProducts(keyword, status, productType, brandId, categoryId, publicOnly, pageable);
        Map<Long, List<ProductCategory>> links = loadCategoryLinks(page.getContent());
        Map<Long, List<BuildingPc>> pcItems = loadBuildingPcLinks(page.getContent());
        Set<Long> allCompIds = pcItems.values().stream()
                .flatMap(List::stream)
                .map(BuildingPc::getProductId)
                .collect(Collectors.toSet());
        Map<Long, Product> compMap = allCompIds.isEmpty() ? Map.of()
                : productRepository.findAllById(allCompIds).stream().collect(Collectors.toMap(Product::getId, p -> p));
        Map<Long, Integer> stockMap = productStockService != null
                ? productStockService.getAvailableStockMap(page.getContent())
                : Map.of();

        return PageResponse.of(page.map(product -> toResponse(
                product,
                links.getOrDefault(product.getId(), List.of()),
                pcItems.getOrDefault(product.getId(), List.of()),
                compMap,
                stockMap.getOrDefault(product.getId(), 0)
        )));
    }

    @Transactional(readOnly = true)
    public ProductResponse getProductById(Long id, boolean publicOnly) {
        Product product = findProduct(id);
        requireVisible(product, publicOnly);
        return toResponse(product);
    }

    @Transactional(readOnly = true)
    public ProductResponse getProductBySlug(String slug, boolean publicOnly) {
        Product product = productRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Sản phẩm", "slug", slug));
        requireVisible(product, publicOnly);
        return toResponse(product);
    }

    @Transactional
    public ProductResponse createProduct(ProductCreateRequest req) {
        String slug = prepareSlug(req.getName(), req.getSlug());
        String code = req.getCode().trim();
        validateUnique(code, slug, null);
        validateReferences(req.getBrandId(), req.getCategoryIds(), req.getPrimaryCategoryId());

        ProductType effectiveType = req.getProductType() == null ? ProductType.OTHER : req.getProductType();
        validateBuildingPcItems(effectiveType, req.getItems(), null);

        Product product = productMapper.toEntity(req);
        product.setName(req.getName().trim());
        product.setCode(code);
        product.setSlug(slug);
        if (req.getPrice() != null) product.setPrice(req.getPrice().longValueExact());
        product.setStatus(req.getStatus() == null ? ProductStatus.ACTIVE : req.getStatus());
        product.setProductType(effectiveType);

        Product saved = productRepository.save(product);
        replaceCategories(saved.getId(), req.getCategoryIds(), req.getPrimaryCategoryId());
        replaceBuildingPcItems(saved.getId(), saved.getProductType(), req.getItems());
        log.info("Đã tạo sản phẩm id: {}", saved.getId());
        if (systemLogPublisher != null) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.CATALOG)
                    .action(SystemLogAction.CREATE)
                    .resourceType("PRODUCT")
                    .resourceId(saved.getId())
                    .resourceCode(saved.getCode())
                    .description("Tạo sản phẩm mới " + saved.getName() + " (" + saved.getCode() + ")")
                    .detailMap(SystemLogPublisher.details(
                            "code", saved.getCode(),
                            "name", saved.getName(),
                            "price", saved.getPrice(),
                            "productType", saved.getProductType() != null ? saved.getProductType().name() : null
                    ))
                    .build());
        }
        return toResponse(saved);
    }

    @Transactional
    public ProductResponse updateProduct(Long id, ProductUpdateRequest req) {
        Product product = lockProduct(id);
        String slug = prepareSlug(req.getName(), req.getSlug());
        String code = req.getCode().trim();
        validateUnique(code, slug, id);
        validateReferences(req.getBrandId(), req.getCategoryIds(), req.getPrimaryCategoryId());
        validateBuildingPcItems(product.getProductType(), req.getItems(), id);

        productMapper.updateEntityFromDto(req, product);
        if (req.getPrice() != null) product.setPrice(req.getPrice().longValueExact());
        product.setName(req.getName().trim());
        product.setCode(code);
        product.setSlug(slug);
        if (req.getStatus() != null) product.setStatus(req.getStatus());
        // productType không cho phép chỉnh sửa, giữ nguyên product.getProductType()

        Product saved = productRepository.save(product);
        replaceCategories(id, req.getCategoryIds(), req.getPrimaryCategoryId());
        replaceBuildingPcItems(id, saved.getProductType(), req.getItems());
        log.info("Đã cập nhật sản phẩm id: {}", id);
        if (systemLogPublisher != null) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.CATALOG)
                    .action(SystemLogAction.UPDATE)
                    .resourceType("PRODUCT")
                    .resourceId(saved.getId())
                    .resourceCode(saved.getCode())
                    .description("Cập nhật thông tin sản phẩm " + saved.getName() + " (" + saved.getCode() + ")")
                    .detailMap(SystemLogPublisher.details(
                            "code", saved.getCode(),
                            "name", saved.getName(),
                            "price", saved.getPrice(),
                            "status", saved.getStatus() != null ? saved.getStatus().name() : null
                    ))
                    .build());
        }
        return toResponse(saved);
    }

    @Transactional
    public ProductResponse updateStatus(Long id, ProductStatus status) {
        Product product = lockProduct(id);
        ProductStatus oldStatus = product.getStatus();
        product.setStatus(status);
        Product saved = productRepository.save(product);
        if (systemLogPublisher != null) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.CATALOG)
                    .action(SystemLogAction.UPDATE_STATUS)
                    .resourceType("PRODUCT")
                    .resourceId(saved.getId())
                    .resourceCode(saved.getCode())
                    .description("Chuyển trạng thái sản phẩm " + saved.getCode() + " từ " + oldStatus + " sang " + status)
                    .detailMap(SystemLogPublisher.details(
                            "oldStatus", oldStatus != null ? oldStatus.name() : null,
                            "newStatus", status != null ? status.name() : null
                    ))
                    .build());
        }
        return toResponse(saved);
    }

    @Transactional
    public void deleteProduct(Long id) {
        Product product = lockProduct(id);
        String productCode = product.getCode();
        String productName = product.getName();
        productRepository.delete(product);
        log.info("Đã xóa mềm sản phẩm id: {}", id);
        if (systemLogPublisher != null) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .module(SystemLogModule.CATALOG)
                    .action(SystemLogAction.DELETE)
                    .resourceType("PRODUCT")
                    .resourceId(id)
                    .resourceCode(productCode)
                    .description("Xóa mềm sản phẩm " + productName + " (" + productCode + ")")
                    .build());
        }
    }

    private Product findProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sản phẩm", "id", id));
    }

    private Product lockProduct(Long id) {
        return productRepository.findForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sản phẩm", "id", id));
    }

    private void requireVisible(Product product, boolean publicOnly) {
        if (publicOnly && product.getStatus() == ProductStatus.INACTIVE) {
            throw new ResourceNotFoundException("Sản phẩm", "id", product.getId());
        }
    }

    private String prepareSlug(String name, String requestedSlug) {
        String slug = SlugUtils.toSlug(requestedSlug == null || requestedSlug.isBlank() ? name : requestedSlug);
        if (slug.isBlank() || slug.length() > 255) {
            throw new BadRequestException("Slug sản phẩm phải có từ 1 đến 255 ký tự sau khi chuẩn hóa.");
        }
        return slug;
    }

    private void validateUnique(String code, String slug, Long id) {
        if (productRepository.countByCodeIncludingDeleted(code, id) > 0) {
            throw new DuplicateResourceException("Sản phẩm", "code", code);
        }
        if (productRepository.countBySlugIncludingDeleted(slug, id) > 0) {
            throw new DuplicateResourceException("Sản phẩm", "slug", slug);
        }
    }

    private void validateReferences(Long brandId, Set<Long> categoryIds, Long primaryCategoryId) {
        if (brandId != null && !brandRepository.existsById(brandId)) {
            throw new ResourceNotFoundException("Thương hiệu", "id", brandId);
        }
        Set<Long> ids = categoryIds == null ? Set.of() : categoryIds;
        if (primaryCategoryId != null && !ids.contains(primaryCategoryId)) {
            throw new BadRequestException("Danh mục chính phải nằm trong danh sách danh mục của sản phẩm.");
        }
        Set<Long> found = categoryRepository.findAllById(ids).stream().map(c -> c.getId()).collect(Collectors.toSet());
        for (Long id : ids) {
            if (!found.contains(id)) throw new ResourceNotFoundException("Danh mục", "id", id);
        }
    }

    private void validateBuildingPcItems(ProductType productType, List<BuildingPcItemRequest> items, Long currentProductId) {
        if (productType == ProductType.PC) {
            // Khi tạo sản phẩm PC mới, bắt buộc phải có ít nhất 1 linh kiện
            if (currentProductId == null && (items == null || items.isEmpty())) {
                throw new BadRequestException("Sản phẩm loại PC phải có ít nhất một linh kiện cấu hình (items).");
            }
            // Khi cập nhật sản phẩm PC, nếu truyền mảng rỗng thì báo lỗi
            if (currentProductId != null && items != null && items.isEmpty()) {
                throw new BadRequestException("Sản phẩm loại PC phải có ít nhất một linh kiện cấu hình (items).");
            }
            if (items != null) {
                Set<Long> itemProductIds = new HashSet<>();
                for (BuildingPcItemRequest item : items) {
                    if (item.getProductId() == null || item.getProductId() <= 0) {
                        throw new BadRequestException("ID linh kiện không hợp lệ.");
                    }
                    if (item.getQuantity() == null || item.getQuantity() < 1) {
                        throw new BadRequestException("Số lượng linh kiện phải lớn hơn hoặc bằng 1.");
                    }
                    if (currentProductId != null && currentProductId.equals(item.getProductId())) {
                        throw new BadRequestException("Bộ PC không thể chứa chính nó làm linh kiện.");
                    }
                    if (!itemProductIds.add(item.getProductId())) {
                        throw new BadRequestException("Linh kiện có ID " + item.getProductId() + " bị trùng lặp trong danh sách.");
                    }
                }
                Map<Long, Product> found = productRepository.findAllById(itemProductIds).stream()
                        .collect(Collectors.toMap(Product::getId, p -> p));
                for (Long pid : itemProductIds) {
                    Product comp = found.get(pid);
                    if (comp == null) {
                        throw new ResourceNotFoundException("Linh kiện", "id", pid);
                    }
                    if (comp.getProductType() == ProductType.PC) {
                        throw new BadRequestException("Không thể thêm sản phẩm loại PC (ID: " + pid + ") làm linh kiện bên trong cấu hình PC khác.");
                    }
                }
            }
        } else {
            if (items != null && !items.isEmpty()) {
                throw new BadRequestException("Chỉ sản phẩm loại PC mới được cấu hình danh sách linh kiện.");
            }
        }
    }

    private void replaceCategories(Long productId, Set<Long> categoryIds, Long primaryCategoryId) {
        productCategoryRepository.deleteLinksByProductId(productId);
        if (categoryIds == null || categoryIds.isEmpty()) return;
        productCategoryRepository.saveAll(categoryIds.stream().map(categoryId -> ProductCategory.builder()
                .productId(productId).categoryId(categoryId).primary(Objects.equals(categoryId, primaryCategoryId)).build()).toList());
    }

    private void replaceBuildingPcItems(Long pcId, ProductType productType, List<BuildingPcItemRequest> items) {
        if (productType != ProductType.PC) {
            buildingPcRepository.deleteByPcId(pcId);
            return;
        }
        if (items == null) {
            return;
        }
        buildingPcRepository.deleteByPcId(pcId);
        List<BuildingPc> records = items.stream().map(item -> BuildingPc.builder()
                .pcId(pcId)
                .productId(item.getProductId())
                .quantity(item.getQuantity())
                .build()
        ).toList();
        buildingPcRepository.saveAll(records);
    }

    private Map<Long, List<ProductCategory>> loadCategoryLinks(List<Product> products) {
        if (products.isEmpty()) return Map.of();
        return productCategoryRepository.findByProductIdIn(products.stream().map(Product::getId).toList())
                .stream().collect(Collectors.groupingBy(ProductCategory::getProductId));
    }

    private Map<Long, List<BuildingPc>> loadBuildingPcLinks(List<Product> products) {
        List<Long> pcIds = products.stream()
                .filter(p -> p.getProductType() == ProductType.PC)
                .map(Product::getId)
                .toList();
        if (pcIds.isEmpty()) return Map.of();
        return buildingPcRepository.findByPcIdIn(pcIds).stream()
                .collect(Collectors.groupingBy(BuildingPc::getPcId));
    }

    private ProductResponse toResponse(Product product) {
        List<ProductCategory> links = productCategoryRepository.findByProductIdIn(List.of(product.getId()));
        List<BuildingPc> bpcList = product.getProductType() == ProductType.PC
                ? buildingPcRepository.findByPcId(product.getId())
                : List.of();
        Map<Long, Product> compMap = Map.of();
        if (!bpcList.isEmpty()) {
            Set<Long> compIds = bpcList.stream().map(BuildingPc::getProductId).collect(Collectors.toSet());
            compMap = productRepository.findAllById(compIds).stream().collect(Collectors.toMap(Product::getId, p -> p));
        }
        int availableStock = productStockService != null ? productStockService.getAvailableStock(product) : 0;
        return toResponse(product, links, bpcList, compMap, availableStock);
    }

    private ProductResponse toResponse(Product product, List<ProductCategory> links,
                                       List<BuildingPc> bpcList, Map<Long, Product> compMap,
                                       int availableStock) {
        ProductResponse response = productMapper.toResponse(product);
        response.setAvailableStock(availableStock);
        response.setCategoryIds(links.stream().map(ProductCategory::getCategoryId).collect(Collectors.toCollection(TreeSet::new)));
        response.setPrimaryCategoryId(links.stream().filter(ProductCategory::isPrimary)
                .map(ProductCategory::getCategoryId).findFirst().orElse(null));
        if (product.getProductType() == ProductType.PC) {
            List<BuildingPcItemResponse> items = bpcList.stream().map(bpc -> {
                Product comp = compMap != null ? compMap.get(bpc.getProductId()) : null;
                return BuildingPcItemResponse.builder()
                        .id(bpc.getId())
                        .productId(bpc.getProductId())
                        .productName(comp != null ? comp.getName() : null)
                        .productCode(comp != null ? comp.getCode() : null)
                        .imageUrl(comp != null ? comp.getImageUrl() : null)
                        .price(comp != null ? comp.getPrice() : null)
                        .quantity(bpc.getQuantity())
                        .build();
            }).toList();
            response.setItems(items);
        } else {
            response.setItems(null);
        }
        return response;
    }
}
