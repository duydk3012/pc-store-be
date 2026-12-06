package com.datn.pc_store.modules.auth;

import com.datn.pc_store.modules.auth.security.CustomUserDetails;
import com.datn.pc_store.modules.auth.service.RefreshTokenService;
import com.datn.pc_store.modules.comment.entity.ProductComment;
import com.datn.pc_store.modules.comment.dto.CommentRequest;
import com.datn.pc_store.modules.comment.repository.ProductCommentRepository;
import com.datn.pc_store.modules.comment.service.CommentService;
import com.datn.pc_store.modules.delivery.entity.Delivery;
import com.datn.pc_store.modules.delivery.enums.DeliveryResourceType;
import com.datn.pc_store.modules.delivery.enums.DeliveryStatus;
import com.datn.pc_store.modules.delivery.handler.DeliveryResourceHandler;
import com.datn.pc_store.modules.delivery.handler.DeliveryResourceHandlerFactory;
import com.datn.pc_store.modules.delivery.repository.DeliveryRepository;
import com.datn.pc_store.modules.delivery.service.DeliveryService;
import com.datn.pc_store.modules.order.controller.OrderController;
import com.datn.pc_store.modules.order.dto.OrderCreateRequest;
import com.datn.pc_store.modules.order.dto.OrderResponse;
import com.datn.pc_store.modules.order.dto.OrderStatusUpdateRequest;
import com.datn.pc_store.modules.order.enums.OrderStatus;
import com.datn.pc_store.modules.order.service.OrderService;
import com.datn.pc_store.modules.product.entity.Product;
import com.datn.pc_store.modules.product.enums.ProductStatus;
import com.datn.pc_store.modules.product.repository.ProductRepository;
import com.datn.pc_store.modules.purchasereturn.entity.PurchaseReturn;
import com.datn.pc_store.modules.purchasereturn.enums.PurchaseReturnStatus;
import com.datn.pc_store.modules.purchasereturn.repository.PurchaseReturnItemRepository;
import com.datn.pc_store.modules.purchasereturn.repository.PurchaseReturnRepository;
import com.datn.pc_store.modules.purchasereturn.service.PurchaseReturnService;
import com.datn.pc_store.modules.review.entity.ProductReview;
import com.datn.pc_store.modules.review.repository.ProductReviewRepository;
import com.datn.pc_store.modules.review.service.ReviewService;
import com.datn.pc_store.modules.user.dto.UserCreateRequest;
import com.datn.pc_store.modules.user.dto.UserResponse;
import com.datn.pc_store.modules.user.entity.User;
import com.datn.pc_store.modules.user.enums.RoleType;
import com.datn.pc_store.modules.user.enums.UserStatus;
import com.datn.pc_store.modules.user.mapper.UserMapper;
import com.datn.pc_store.modules.user.repository.UserRepository;
import com.datn.pc_store.modules.user.service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.ArrayList;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StaffServiceAuthorizationTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserMapper userMapper;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private RefreshTokenService refreshTokenService;

    @InjectMocks
    private UserService userService;

    @Mock
    private DeliveryRepository deliveryRepository;
    @Mock
    private DeliveryResourceHandlerFactory handlerFactory;

    @InjectMocks
    private DeliveryService deliveryService;

    @Mock
    private ProductReviewRepository reviewRepository;
    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ReviewService reviewService;

    @Mock
    private ProductCommentRepository commentRepository;

    @InjectMocks
    private CommentService commentService;

    @Mock
    private PurchaseReturnRepository purchaseReturnRepository;

    @InjectMocks
    private PurchaseReturnService purchaseReturnService;

    @Mock
    private OrderService orderService;

    @InjectMocks
    private OrderController orderController;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private CustomUserDetails authenticateAs(Long id, RoleType role) {
        User user = User.builder()
                .id(id)
                .username("test_" + role.name().toLowerCase())
                .fullName(role.getLabel())
                .role(role)
                .status(UserStatus.ACTIVE)
                .build();
        CustomUserDetails principal = new CustomUserDetails(user);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities())
        );
        return principal;
    }

    @Test
    @DisplayName("UserService.createUser: STAFF_SALES tạo được CUSTOMER ACTIVE; chặn tạo ADMIN/STAFF hoặc BANNED")
    void staffSalesCanOnlyCreateActiveCustomer() {
        authenticateAs(20L, RoleType.STAFF_SALES);

        UserCreateRequest forbiddenRoleReq = UserCreateRequest.builder()
                .username("staff_new")
                .password("Pass1234!")
                .fullName("Nhân viên")
                .email("staff@pcstore.vn")
                .role(RoleType.ADMIN)
                .status(UserStatus.ACTIVE)
                .build();
        assertThrows(AccessDeniedException.class, () -> userService.createUser(forbiddenRoleReq));

        UserCreateRequest forbiddenStatusReq = UserCreateRequest.builder()
                .username("cust_banned")
                .password("Pass1234!")
                .fullName("Khách")
                .email("banned@pcstore.vn")
                .role(RoleType.CUSTOMER)
                .status(UserStatus.BANNED)
                .build();
        assertThrows(AccessDeniedException.class, () -> userService.createUser(forbiddenStatusReq));
        verify(userRepository, never()).save(any());

        UserCreateRequest validCustomerReq = UserCreateRequest.builder()
                .username("cust_valid")
                .password("Pass1234!")
                .fullName("Nguyễn Khách Hàng")
                .email("cust@pcstore.vn")
                .role(RoleType.CUSTOMER)
                .status(UserStatus.ACTIVE)
                .build();
        User mapped = User.builder().username("cust_valid").email("cust@pcstore.vn").fullName("Nguyễn Khách Hàng").build();
        User saved = User.builder().id(99L).username("cust_valid").role(RoleType.CUSTOMER).status(UserStatus.ACTIVE).build();
        when(userRepository.existsByUsername("cust_valid")).thenReturn(false);
        when(userRepository.existsByEmail("cust@pcstore.vn")).thenReturn(false);
        when(userMapper.toEntity(validCustomerReq)).thenReturn(mapped);
        when(passwordEncoder.encode("Pass1234!")).thenReturn("encoded");
        when(userRepository.save(mapped)).thenReturn(saved);
        when(userMapper.toResponse(saved)).thenReturn(UserResponse.builder().id(99L).role(RoleType.CUSTOMER).status(UserStatus.ACTIVE).build());

        UserResponse res = userService.createUser(validCustomerReq);
        assertEquals(RoleType.CUSTOMER, res.getRole());
        assertEquals(UserStatus.ACTIVE, res.getStatus());
    }

    @Test
    @DisplayName("DeliveryService.updateStatus: STAFF_SALES cập nhật được vận đơn ORDER, bị chặn với PURCHASE_RETURN")
    void staffSalesCanUpdateOrderDeliveryOnly() {
        authenticateAs(21L, RoleType.STAFF_SALES);

        Delivery returnDelivery = Delivery.builder()
                .id(1L)
                .resourceType(DeliveryResourceType.PURCHASE_RETURN)
                .resourceId(50L)
                .status(DeliveryStatus.IN_TRANSIT)
                .build();
        when(deliveryRepository.findForUpdate(1L)).thenReturn(Optional.of(returnDelivery));

        assertThrows(AccessDeniedException.class,
                () -> deliveryService.updateStatus(1L, DeliveryStatus.DELIVERED, 21L));

        Delivery orderDelivery = Delivery.builder()
                .id(2L)
                .resourceType(DeliveryResourceType.ORDER)
                .resourceId(60L)
                .status(DeliveryStatus.IN_TRANSIT)
                .build();
        DeliveryResourceHandler orderHandler = mock(DeliveryResourceHandler.class);
        when(deliveryRepository.findForUpdate(2L)).thenReturn(Optional.of(orderDelivery));
        when(handlerFactory.get(DeliveryResourceType.ORDER)).thenReturn(orderHandler);
        when(deliveryRepository.saveAndFlush(orderDelivery)).thenReturn(orderDelivery);
        when(orderHandler.getResourceCode(60L)).thenReturn("ORD-60");

        var updated = deliveryService.updateStatus(2L, DeliveryStatus.DELIVERED, 21L);
        assertEquals(DeliveryStatus.DELIVERED, updated.getStatus());
    }

    @Test
    @DisplayName("ReviewService & CommentService: STAFF_SALES xóa được đánh giá/bình luận vi phạm nhưng không sửa nội dung của người khác")
    void staffSalesCanDeleteReviewsAndCommentsButCannotEditOthers() {
        CustomUserDetails salesActor = authenticateAs(30L, RoleType.STAFF_SALES);
        Product activeProduct = Product.builder().id(10L).status(ProductStatus.ACTIVE).build();
        when(productRepository.findById(10L)).thenReturn(Optional.of(activeProduct));

        ProductReview review = new ProductReview();
        review.setId(5L);
        review.setProductId(10L);
        review.setCustomerId(999L);
        when(reviewRepository.findByIdAndProductId(5L, 10L)).thenReturn(Optional.of(review));

        reviewService.delete(10L, 5L, salesActor);
        verify(reviewRepository).delete(review);

        ProductComment comment = new ProductComment();
        comment.setId(7L);
        comment.setProductId(10L);
        comment.setCreatedBy(999L);
        comment.setContent("Spam comment");
        when(commentRepository.findByIdAndProductId(7L, 10L)).thenReturn(Optional.of(comment));

        assertThrows(AccessDeniedException.class,
                () -> commentService.update(10L, 7L, new CommentRequest("Edited by other")));

        commentService.delete(10L, 7L);
        assertTrue(comment.isDeleted());
        verify(commentRepository).saveAndFlush(comment);
    }

    @Test
    @DisplayName("OrderController: STAFF_WAREHOUSE không có cờ quản lý trạng thái đơn/tạo đơn hộ; STAFF_SALES có đủ 2 cờ")
    void orderControllerPassesRoleScopedStaffFlags() {
        OrderCreateRequest createReq = new OrderCreateRequest();
        OrderStatusUpdateRequest statusReq = new OrderStatusUpdateRequest();
        statusReq.setStatus(OrderStatus.CONFIRMED);

        when(orderService.createOrder(any(), any(), anyBoolean())).thenReturn(OrderResponse.builder().id(1L).build());
        when(orderService.updateStatus(eq(1L), eq(OrderStatus.CONFIRMED), any(), anyBoolean())).thenReturn(OrderResponse.builder().id(1L).build());

        authenticateAs(40L, RoleType.STAFF_WAREHOUSE);
        orderController.createOrder(createReq);
        orderController.updateStatus(1L, statusReq);
        verify(orderService).createOrder(createReq, 40L, false);
        verify(orderService).updateStatus(1L, OrderStatus.CONFIRMED, 40L, false);

        authenticateAs(41L, RoleType.STAFF_SALES);
        orderController.createOrder(createReq);
        orderController.updateStatus(1L, statusReq);
        verify(orderService).createOrder(createReq, 41L, true);
        verify(orderService).updateStatus(1L, OrderStatus.CONFIRMED, 41L, true);
    }

    @Test
    @DisplayName("PurchaseReturnService.deleteReturn: MANAGER xóa được phiếu hoàn NCC PENDING do người khác tạo; STAFF_WAREHOUSE không xóa được phiếu người khác")
    void managerCanDeletePendingPurchaseReturnCreatedByStaff() {
        PurchaseReturn pr = PurchaseReturn.builder()
                .id(77L)
                .code("PR-77")
                .status(PurchaseReturnStatus.PENDING)
                .items(new ArrayList<>())
                .build();
        pr.setCreatedBy(100L);
        when(purchaseReturnRepository.findForUpdate(77L)).thenReturn(Optional.of(pr));

        authenticateAs(101L, RoleType.STAFF_WAREHOUSE);
        assertThrows(AccessDeniedException.class, () -> purchaseReturnService.deleteReturn(77L));

        authenticateAs(102L, RoleType.MANAGER);
        purchaseReturnService.deleteReturn(77L);
        verify(purchaseReturnRepository).delete(pr);
    }
}
