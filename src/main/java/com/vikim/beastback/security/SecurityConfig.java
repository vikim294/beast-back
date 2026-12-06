package com.vikim.beastback.security;

import jakarta.servlet.http.Cookie;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;

@Slf4j
@Configuration
// 当前依赖没有引入 Boot Security 自动配置模块
// @EnableMethodSecurity 不会创建 HttpSecurity
// 需要通过 Boot Security starter 或显式 @EnableWebSecurity 启用 Web 安全配置，否则 HttpSecurity 参数无法注入
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            RestAuthenticationEntryPoint authenticationEntryPoint,
            RestAccessDeniedHandler accessDeniedHandler
    ) throws Exception {
        http
                // todo csrf token
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session
                        .sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )
                .authorizeHttpRequests(authorize -> authorize
                        // permitAll()：允许未认证的请求 访问这些路径
                        // permitAll() 不会跳过 JWT 认证过滤器
                        .requestMatchers(
                                HttpMethod.POST,
                                "/auth/verification-code",
                                "/auth/login"
                        ).permitAll()
                        .requestMatchers(HttpMethod.GET, "/version").permitAll()
                        .anyRequest().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                        .bearerTokenResolver(
                                cookieBearerTokenResolver()
                        )
                        .jwt(Customizer.withDefaults())
                );

        return http.build();
    }

    @Bean
    public BearerTokenResolver cookieBearerTokenResolver() {
        return request -> {
            String method = request.getMethod();
            String path = request.getServletPath();

            log.debug("🛜 {} {}", method, path);

            // 匿名路径直接返回 null：不使用已有 JWT 进行认证，忽略已有 JWT
            // 这样即使浏览器带着过期 JWT 访问这些匿名路径，也不会尝试认证，否则过期 JWT 认证时会 401，导致无法重新登录
            boolean anonymousEndpoint =
                    ("POST".equals(method) && ("/auth/login".equals(path) || "/auth/verification-code".equals(path)))
                            || ("GET".equals(method) && "/version".equals(path));

            if (anonymousEndpoint) {
                return null;
            }

            Cookie[] cookies = request.getCookies();
            if (cookies == null) {
                return null;
            }

            for (Cookie cookie : cookies) {
                if ("access_token".equals(cookie.getName())) {
                    String token = cookie.getValue();
                    return token == null || token.isBlank() ? null : token;
                }
            }

            return null;
        };
    }
}
