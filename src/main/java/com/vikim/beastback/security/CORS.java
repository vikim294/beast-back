package com.vikim.beastback.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Component
public class CORS {
    @Value("${cors.allowed-origins}")
    String corsAllowedOrigins;

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration =
                new CorsConfiguration();

        configuration.setAllowedOrigins(
                List.of(corsAllowedOrigins.split(","))
        );

        configuration.setAllowedMethods(
                List.of(
                        "GET",
                        "POST",
                        "PUT",
                        "PATCH",
                        "DELETE",
                        "OPTIONS"
                )
        );

        // 允许前端发送的请求头
        configuration.setAllowedHeaders(
                List.of(
                        "Content-Type",
                        "X-Request-Id",
                        "X-Trace-Id"
                )
        );

        // 允许浏览器前端读取响应中的排查 ID，然后就可以交给后端，让后端排查 bug
        configuration.setExposedHeaders(
                List.of(
                        "X-Request-Id",
                        "X-Trace-Id",
                        "Content-Disposition"
                )
        );

        // 允许跨域请求携带 cookie
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration(
                "/**",
                configuration
        );

        return source;
    }
}
