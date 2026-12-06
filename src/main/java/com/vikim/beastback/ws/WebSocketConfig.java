package com.vikim.beastback.ws;


import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
// 启用 Spring 通过 WebSocketHandler 进行的 WebSocket 请求处理
@EnableWebSocket
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketConfigurer {

    private final GameWebSocketHandler handler;

    @Value("${cors.allowed-origins}")
    String corsAllowedOrigins;

    @Override
    public void registerWebSocketHandlers(
            WebSocketHandlerRegistry registry) {

        // 将指定路径上的 WebSocket 握手和后续 WebSocket 通信交给对应 Handler
        registry.addHandler(handler, "/ws/game")
                // 指定允许哪些浏览器页面来源跨域建立 WebSocket 连接
                .setAllowedOrigins(corsAllowedOrigins.split(","));
    }
}
