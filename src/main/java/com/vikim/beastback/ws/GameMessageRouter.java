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

            case "BROADCAST_MSG" -> handleBroadcast(session, request);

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

    private void handleFlip(WebSocketSession session, WsRequest request) throws IOException {
        // 校验 data
        if (request.data() == null
                || !request.data().isObject()) {
            error(session, request.requestId(),
                    "INVALID_ARGUMENT",
                    "data 必须是对象");
            return;
        }

        // 解析 data
        FlipCommand command;

        try {
            command = objectMapper.treeToValue(
                    request.data(),
                    FlipCommand.class
            );
        } catch (JacksonException e) {
            error(session, request.requestId(),
                    "INVALID_ARGUMENT",
                    "翻牌参数格式错误");
            return;
        }

        // 4. 执行 Bean Validation
        if (!validator.validate(command).isEmpty()) {
            error(session, request.requestId(),
                    "INVALID_ARGUMENT",
                    "翻牌参数不合法");
            return;
        }

        // todo 当前并未真正执行翻牌操作！

        // ack
        wsSession.send(
                session,
                new WsResponse(
                        "ACK",
                        request.requestId(),
                        Map.of("status", "VALIDATED_ONLY")
                )
        );
    }

    private void handleBroadcast(WebSocketSession session, WsRequest request) throws IOException {
        wsSession.broadcast(new WsResponse(
                "BROADCAST",
                null,
                "来自" + session.getId() + "的广播:" + request.data()
        ));
    }
}
