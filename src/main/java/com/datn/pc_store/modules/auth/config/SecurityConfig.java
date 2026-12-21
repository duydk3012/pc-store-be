package com.datn.pc_store.modules.auth.config;

import com.datn.pc_store.modules.auth.security.JwtAuthFilter;
import jakarta.servlet.DispatcherType;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    @Value("${app.cors.allowed-origins}")
    private List<String> allowedOrigin;

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        String reviews = "/api/products/{productId}/reviews";
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                        .accessDeniedHandler((req, res, ex) -> res.setStatus(HttpStatus.FORBIDDEN.value())))
                .authorizeHttpRequests(a -> a
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        // Public authentication and API documentation.
                        .requestMatchers("/api/auth/login", "/api/auth/register",
                                "/api/auth/refresh", "/api/auth/logout",
                                "/api/auth/forgot-password", "/api/auth/reset-password").permitAll()
                        .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()

                        // Public payment methods, ZaloPay Server-to-Server Callback, Return URL & Status check
                        .requestMatchers(HttpMethod.GET, "/api/payments/methods",
                                "/api/payments/zalopay/return",
                                "/api/payments/zalopay/status/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/payments/zalopay/callback").permitAll()

                        // Authorize reviews before the broader public catalog matcher.
                        // ReviewService checks the completed purchase and review ownership on writes.
                        .requestMatchers(HttpMethod.GET, reviews, reviews + "/{id}").permitAll()
                        .requestMatchers(reviews, reviews + "/**").authenticated()

                        // Favorites belong to the signed-in customer and are private to that account.
                        .requestMatchers("/api/favorites", "/api/favorites/**").hasRole("CUSTOMER")

                        // Cart-based recommendations require an authenticated user session.
                        .requestMatchers(HttpMethod.GET, "/api/recommendations/for-cart").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/categories/**", "/api/brands/**", "/api/products/**", "/api/recommendations/**").permitAll()

                        // Recommendation & SPMF Data Mining management for Admin and Manager
                        .requestMatchers("/api/admin/recommendations", "/api/admin/recommendations/**",
                                "/api/admin/mining", "/api/admin/mining/**")
                        .hasAnyRole("ADMIN", "MANAGER")

                        // Warranty policies: staff/manager can view; only Admin can modify.
                        .requestMatchers(HttpMethod.GET, "/api/admin/warranty-policies", "/api/admin/warranty-policies/**")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_TECH", "STAFF_SALES", "STAFF_WAREHOUSE")
                        .requestMatchers("/api/admin/warranty-policies", "/api/admin/warranty-policies/**")
                        .hasRole("ADMIN")

                        // Product warranties: internal staff can view; extend/void require Admin, Manager, or Tech.
                        .requestMatchers(HttpMethod.GET, "/api/admin/warranties", "/api/admin/warranties/**")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_TECH", "STAFF_SALES", "STAFF_WAREHOUSE")
                        .requestMatchers(HttpMethod.POST, "/api/admin/warranties/*/extend")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_TECH")
                        .requestMatchers(HttpMethod.PATCH, "/api/admin/warranties/*/void")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_TECH")

                        // Warranty requests, technical handling & replacement part serial assignment.
                        .requestMatchers(HttpMethod.GET, "/api/admin/warranty-requests", "/api/admin/warranty-requests/**")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_TECH", "STAFF_SALES", "STAFF_WAREHOUSE")
                        .requestMatchers(HttpMethod.POST, "/api/admin/warranty-requests")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_SALES", "STAFF_TECH")
                        .requestMatchers(HttpMethod.PUT, "/api/admin/warranty-requests/*/technical")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_TECH")
                        .requestMatchers(HttpMethod.POST, "/api/admin/warranty-requests/*/exchange")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_TECH", "STAFF_SALES")
                        .requestMatchers(HttpMethod.POST, "/api/admin/warranty-requests/*/parts")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_TECH", "STAFF_WAREHOUSE")
                        .requestMatchers(HttpMethod.PUT, "/api/admin/warranty-requests/*/parts/*/assign-serials")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_WAREHOUSE", "STAFF_TECH")
                        .requestMatchers(HttpMethod.DELETE, "/api/admin/warranty-requests/*/parts/*/serials/*")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_WAREHOUSE", "STAFF_TECH")

                        // Warranty spare parts: warehouse and tech manage part statuses; internal staff can view.
                        .requestMatchers(HttpMethod.GET, "/api/admin/warranty-parts", "/api/admin/warranty-parts/**")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_WAREHOUSE", "STAFF_TECH", "STAFF_SALES")
                        .requestMatchers(HttpMethod.PATCH, "/api/admin/warranty-parts/*/status")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_WAREHOUSE", "STAFF_TECH")

                        // System logs and audit trail for Admin only (STT 10)
                        .requestMatchers("/api/admin/system-logs", "/api/admin/system-logs/**")
                        .hasRole("ADMIN")

                        // User directory & customer creation for Sales/Manager/Tech (UserService restricts STAFF_SALES to CUSTOMER accounts; updates/deletes stay ADMIN-only).
                        .requestMatchers(HttpMethod.GET, "/api/admin/users", "/api/admin/users/**")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_SALES", "STAFF_TECH")
                        .requestMatchers(HttpMethod.POST, "/api/admin/users")
                        .hasAnyRole("ADMIN", "STAFF_SALES")

                        // Admin reviews & comments moderation listing
                        .requestMatchers(HttpMethod.GET, "/api/admin/reviews", "/api/admin/comments")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_SALES")

                        // Read-only master data lookups shared with staff roles (writes stay ADMIN-only).
                        .requestMatchers(HttpMethod.GET,
                                "/api/admin/products", "/api/admin/products/**",
                                "/api/admin/categories", "/api/admin/categories/**",
                                "/api/admin/brands", "/api/admin/brands/**",
                                "/api/admin/suppliers", "/api/admin/suppliers/**")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_WAREHOUSE", "STAFF_SALES", "STAFF_TECH")

                        // Administrative catalog, users, suppliers and other admin endpoints.
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")

                        // Purchase orders: warehouse staff can read, managers can also modify.
                        .requestMatchers(HttpMethod.GET, "/api/purchase-orders", "/api/purchase-orders/**")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_WAREHOUSE")
                        .requestMatchers("/api/purchase-orders", "/api/purchase-orders/**")
                        .hasAnyRole("ADMIN", "MANAGER")

                        // Warehouse documents: goods receipts (Manager & Warehouse), supplier returns (Warehouse can read & handover; Manager/Admin can create/edit/delete/approve).
                        .requestMatchers("/api/goods-receipts", "/api/goods-receipts/**")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_WAREHOUSE")
                        .requestMatchers(HttpMethod.GET, "/api/purchase-returns", "/api/purchase-returns/**")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_WAREHOUSE")
                        .requestMatchers(HttpMethod.PATCH, "/api/purchase-returns/*/status")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_WAREHOUSE")
                        .requestMatchers("/api/purchase-returns", "/api/purchase-returns/**")
                        .hasAnyRole("ADMIN", "MANAGER")

                        // Deliveries: Sales can view/sync status; Warehouse, Manager, and Admin can also create/edit handover.
                        .requestMatchers(HttpMethod.GET, "/api/deliveries", "/api/deliveries/**")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_WAREHOUSE", "STAFF_SALES")
                        .requestMatchers(HttpMethod.PATCH, "/api/deliveries/*/status")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_WAREHOUSE", "STAFF_SALES")
                        .requestMatchers("/api/deliveries", "/api/deliveries/**")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_WAREHOUSE")
                        .requestMatchers("/api/product-serials", "/api/product-serials/**")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_WAREHOUSE", "STAFF_TECH", "STAFF_SALES")

                        // Public warranty lookup by serial & customer personal warranties.
                        .requestMatchers(HttpMethod.GET,
                                "/api/warranties/lookup",
                                "/api/warranties/lookup/**",
                                "/api/warranties/by-serial/**")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/warranties/my")
                        .hasRole("CUSTOMER")

                        // Warranty lookup and intake.
                        .requestMatchers("/api/warranties", "/api/warranties/**",
                                "/api/warranty-requests", "/api/warranty-requests/**")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_SALES", "STAFF_TECH")

                        // Orders: serial assignment and carrier handover restricted to authorized staff.
                        // Order completion, creation, updates, and reads require authentication.
                        .requestMatchers("/api/cart", "/api/cart/**").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/orders/*/assign-serials")
                        .hasAnyRole("ADMIN", "STAFF_WAREHOUSE")
                        .requestMatchers(HttpMethod.POST, "/api/orders/*/handover")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_WAREHOUSE")
                        .requestMatchers(HttpMethod.POST, "/api/orders/*/complete")
                        .authenticated()
                        .requestMatchers(HttpMethod.DELETE, "/api/orders", "/api/orders/**")
                        .hasAnyRole("ADMIN", "MANAGER")
                        .requestMatchers("/api/orders", "/api/orders/**").authenticated()

                        // Payments: COD confirmation by Manager/Sales (and Admin for testing) - STT 25.1
                        .requestMatchers(HttpMethod.POST, "/api/payments/*/cod/confirm")
                        .hasAnyRole("ADMIN", "MANAGER", "STAFF_SALES")
                        .requestMatchers("/api/payments", "/api/payments/**").authenticated()

                        // Remaining auth operations and comment writes require a logged-in user.
                        .anyRequest().authenticated())
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager (AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration cfg = new CorsConfiguration();
        cfg.setAllowedOrigins(allowedOrigin);
        cfg.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cfg.setAllowedHeaders(List.of("*"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cfg);
        return source;
    }

}
