package com.vikim.beastback.ws;

import com.vikim.beastback.gameroom.RoomCommandHandler;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Map;

// 路由 ws 消息，根据 type 交给不同的处理逻辑
@Component
@RequiredArgsConstructor
public class GameMessageRouter {

    private final WsSession wsSession;
    private final ObjectMapper objectMapper;
    private final Validator validator;
    private final RoomCommandHandler roomCommandHandler;

    public void route(WebSocketSession session, String payload) throws IOException {
        WsRequest request;

        // 1. 解析外层 JSON
        try {
            request = objectMapper.readValue(
                    payload, WsRequest.class);
        } catch (JacksonException e) {
            error(session, null,
                    "BAD_JSON", "消息 JSON 格式错误");
            return;
        }

        // 2. 校验统一消息结构
        if (request == null
                || request.type() == null
                || request.type().isBlank()) {
            error(session, null,
                    "BAD_REQUEST", "缺少消息类型");
            return;
        }

        if (request.requestId() == null
                || request.requestId().isBlank()) {
            error(session, null,
                    "BAD_REQUEST", "缺少 requestId");
            return;
        }

        // 3. 根据 type 分发业务
        switch (request.type()) {
            case "PING" -> wsSession.send(
                    session,
                    new WsResponse(
                            "PONG",
                            request.requestId(),
                            Map.of("alive", true)
                    )
            );

            // 房间相关消息，交给专门的房间 service 处理
            case "CREATE_ROOM", "JOIN_ROOM", "LEAVE_ROOM",
                 "PLAYER_PREPARE", "PLAYER_CANCEL_PREPARE",
                 "ROOM_CHAT_MSG",
                 "REVEAL_CARD", "MOVE_CARD",
                 "SURRENDER" ->
                    roomCommandHandler.handle(session, request);

            default -> error(
                    session,
                    request.requestId(),
                    "UNKNOWN_TYPE",
                    "不支持的消息类型"
            );
        }

    }

    private void error(WebSocketSession session, String requestId, String code, String message) throws IOException {
        wsSession.send(session, new WsResponse(
                "ERROR",
                requestId,
                Map.of(
                        "code", code,
                        "message", message
                )
        ));
    }

}
