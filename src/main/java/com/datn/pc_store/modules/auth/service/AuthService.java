package com.datn.pc_store.modules.auth.service;

import com.datn.pc_store.modules.auth.dto.AuthResponse;
import com.datn.pc_store.modules.auth.dto.LoginRequest;
import com.datn.pc_store.modules.auth.dto.RegisterRequest;
import com.datn.pc_store.modules.auth.dto.UpdateProfileRequest;
import com.datn.pc_store.modules.user.dto.UserResponse;
import com.datn.pc_store.modules.auth.entity.RefreshToken;
import com.datn.pc_store.modules.systemlog.dto.SystemLogCreateCommand;
import com.datn.pc_store.modules.systemlog.enums.SystemLogAction;
import com.datn.pc_store.modules.systemlog.enums.SystemLogModule;
import com.datn.pc_store.modules.systemlog.enums.SystemLogStatus;
import com.datn.pc_store.modules.systemlog.event.SystemLogPublisher;
import com.datn.pc_store.modules.user.entity.User;
import com.datn.pc_store.modules.user.enums.RoleType;
import com.datn.pc_store.modules.user.enums.UserStatus;
import com.datn.pc_store.modules.user.repository.UserRepository;
import com.datn.pc_store.modules.auth.security.JwtService;
import org.springframework.security.core.AuthenticationException;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final SystemLogPublisher systemLogPublisher;

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String username = req.username().trim();
        String email = req.email().trim();
        if (userRepository.existsByUsername(username)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Username đã tồn tại!"
            );
        }
        if (userRepository.existsByEmail(email) || userRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email đã tồn tại!"
            );
        }

        String fullName = (req.fullName() != null && !req.fullName().isBlank())
                ? req.fullName().trim()
                : username;

        User user = userRepository.save(User.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode(req.password()))
                .fullName(fullName)
                .email(email)
                .phoneNumber(req.phoneNumber())
                .address(req.address())
                .role(RoleType.CUSTOMER)
                .status(UserStatus.ACTIVE)
                .build());

        if (systemLogPublisher != null) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .userId(user.getId())
                    .username(user.getUsername())
                    .userRole(user.getRole())
                    .module(SystemLogModule.AUTH)
                    .action(SystemLogAction.CREATE)
                    .status(SystemLogStatus.SUCCESS)
                    .resourceType("USER")
                    .resourceId(user.getId())
                    .resourceCode(user.getUsername())
                    .description("Đăng ký tài khoản khách hàng mới: " + user.getUsername())
                    .detailMap(SystemLogPublisher.details("username", user.getUsername(), "email", user.getEmail(), "role", user.getRole() != null ? user.getRole().name() : null))
                    .build());
        }

        return issueTokens(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest req) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(req.username(), req.password())
            );
        } catch (AuthenticationException ex) {
            if (systemLogPublisher != null) {
                systemLogPublisher.publish(SystemLogCreateCommand.builder()
                        .username(req.username())
                        .module(SystemLogModule.AUTH)
                        .action(SystemLogAction.LOGIN)
                        .status(SystemLogStatus.FAILED)
                        .resourceType("USER")
                        .resourceCode(req.username())
                        .description("Đăng nhập thất bại với tài khoản " + req.username())
                        .detailMap(SystemLogPublisher.details("username", req.username(), "reason", ex.getClass().getSimpleName()))
                        .build());
            }
            throw ex;
        }
        User user = userRepository.findByUsername(req.username()).orElseThrow();
        if (systemLogPublisher != null) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .userId(user.getId())
                    .username(user.getUsername())
                    .userRole(user.getRole())
                    .module(SystemLogModule.AUTH)
                    .action(SystemLogAction.LOGIN)
                    .status(SystemLogStatus.SUCCESS)
                    .resourceType("USER")
                    .resourceId(user.getId())
                    .resourceCode(user.getUsername())
                    .description("Người dùng " + user.getUsername() + " đăng nhập hệ thống thành công")
                    .detailMap(SystemLogPublisher.details("username", user.getUsername(), "role", user.getRole() != null ? user.getRole().name() : null))
                    .build());
        }
        return issueTokens(user);
    }

    /** noRollbackFor: để việc thu hồi hàng loạt khi phát hiện dùng lại token vẫn được lưu. */
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthResponse refresh(String rawToken) {
        RefreshToken stored = refreshTokenService.findByRaw(rawToken)
                .orElseThrow(() -> unauthorized("Refresh token không hợp lệ"));
        if (stored.isRevoked()) {
            // Token đã dùng/thu hồi mà bị dùng lại -> nghi bị đánh cắp
            refreshTokenService.revokeAllByUser(stored.getUserId());
            throw unauthorized("Refresh token đã bị thu hồi!");
        }
        if (stored.getExpiresAt().isBefore(Instant.now())) {
            throw unauthorized("Refresh token đã hết hạn!");
        }

        User user = userRepository.findById(stored.getUserId())
                .orElseThrow(() -> unauthorized("Người dùng không tồn tại!"));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản không còn hoạt động!");
        }

        stored.setRevoked(true); // xoay vòng: token cũ hết giá trị
        return issueTokens(user);
    }

    /** Đăng xuất thiết bị hiện tại. Luôn thành công (idempotent). */
    @Transactional
    public void logout(String rawToken) {
        refreshTokenService.findByRaw(rawToken).ifPresent(t -> {
            t.setRevoked(true);
            if (systemLogPublisher != null) {
                User user = userRepository.findById(t.getUserId()).orElse(null);
                systemLogPublisher.publish(SystemLogCreateCommand.builder()
                        .userId(user != null ? user.getId() : t.getUserId())
                        .username(user != null ? user.getUsername() : null)
                        .userRole(user != null ? user.getRole() : null)
                        .module(SystemLogModule.AUTH)
                        .action(SystemLogAction.LOGOUT)
                        .status(SystemLogStatus.SUCCESS)
                        .resourceType("USER")
                        .resourceId(t.getUserId())
                        .resourceCode(user != null ? user.getUsername() : null)
                        .description("Đăng xuất thiết bị hiện tại" + (user != null ? (" của tài khoản " + user.getUsername()) : ""))
                        .build());
            }
        });
    }

    /** Đăng xuất mọi thiết bị. */
    @Transactional
    public void logoutAll(Long userId) {
        User user = userRepository.findById(userId).orElseThrow();
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.saveAndFlush(user);
        refreshTokenService.revokeAllByUser(userId);
        if (systemLogPublisher != null) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .userId(user.getId())
                    .username(user.getUsername())
                    .userRole(user.getRole())
                    .module(SystemLogModule.AUTH)
                    .action(SystemLogAction.LOGOUT)
                    .status(SystemLogStatus.SUCCESS)
                    .resourceType("USER")
                    .resourceId(user.getId())
                    .resourceCode(user.getUsername())
                    .description("Thu hồi toàn bộ phiên đăng nhập của tài khoản " + user.getUsername())
                    .build());
        }
    }

    /** Cập nhật thông tin cá nhân của tài khoản đang đăng nhập (STT 6). */
    @Transactional
    public UserResponse updateProfile(Long userId, UpdateProfileRequest req) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> unauthorized("Người dùng không tồn tại!"));

        if (req.fullName() != null) {
            String trimmedName = req.fullName().trim();
            if (!trimmedName.isEmpty()) {
                user.setFullName(trimmedName);
            }
        }
        if (req.phoneNumber() != null) {
            String trimmedPhone = req.phoneNumber().trim();
            user.setPhoneNumber(trimmedPhone.isEmpty() ? null : trimmedPhone);
        }
        if (req.address() != null) {
            String trimmedAddress = req.address().trim();
            user.setAddress(trimmedAddress.isEmpty() ? null : trimmedAddress);
        }

        User saved = userRepository.save(user);

        if (systemLogPublisher != null) {
            systemLogPublisher.publish(SystemLogCreateCommand.builder()
                    .userId(saved.getId())
                    .username(saved.getUsername())
                    .userRole(saved.getRole())
                    .module(SystemLogModule.AUTH)
                    .action(SystemLogAction.UPDATE)
                    .status(SystemLogStatus.SUCCESS)
                    .resourceType("USER")
                    .resourceId(saved.getId())
                    .resourceCode(saved.getUsername())
                    .description("Cập nhật thông tin tài khoản cá nhân: " + saved.getUsername())
                    .build());
        }

        return UserResponse.builder()
                .id(saved.getId())
                .username(saved.getUsername())
                .fullName(saved.getFullName())
                .email(saved.getEmail())
                .emailVerified(saved.isEmailVerified())
                .phoneNumber(saved.getPhoneNumber())
                .address(saved.getAddress())
                .citizenIdentificationCard(saved.getCitizenIdentificationCard())
                .role(saved.getRole())
                .status(saved.getStatus())
                .createdDate(saved.getCreatedDate())
                .createdBy(saved.getCreatedBy())
                .lastModifiedDate(saved.getLastModifiedDate())
                .lastModifiedBy(saved.getLastModifiedBy())
                .build();
    }

    private AuthResponse issueTokens(User user) {
        return new AuthResponse(
                jwtService.generateToken(user),
                refreshTokenService.issue(user.getId()),
                "Bearer",
                jwtService.getExpirationMs(),
                user.getUsername(),
                user.getFullName(),
                user.getRole()
        );
    }

    private static ResponseStatusException unauthorized(String msg) {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, msg);
    }

}
