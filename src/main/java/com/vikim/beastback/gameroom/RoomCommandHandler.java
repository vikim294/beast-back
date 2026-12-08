package com.vikim.beastback.gameroom;

import com.vikim.beastback.player.PlayerService;
import com.vikim.beastback.ws.WsRequest;
import com.vikim.beastback.ws.WsResponse;
import com.vikim.beastback.ws.WsSession;
import com.vikim.beastback.common.BusinessException;
import com.vikim.beastback.common.ErrorCode;
import com.vikim.beastback.common.UserAuthentication;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.Set;

// 接收创建、加入、退出房间的命令 然后调用 GameRoomService 进行实际的房间操作
// 此外，回复 ACK 或 ERROR 消息，广播房间成员变化的消息
@Component
@RequiredArgsConstructor
public class RoomCommandHandler {

    private final GameRoomService gameRoomService;
    private final WsSession wsSession;
    private final ObjectMapper objectMapper;

    private Long getUserId(WebSocketSession session){
        return UserAuthentication.getUserId(session.getPrincipal());
    }

    public void handle(WebSocketSession session, WsRequest request) throws IOException {
        try {
            switch (request.type()) {
                case "CREATE_ROOM" -> {
                    RoomSnapshot room = gameRoomService.create(session);

                    ack(session, request.requestId(), Map.of("roomId", room.roomId()));

                    notifyRoom(room);
                }

                case "JOIN_ROOM" -> {
                    RoomSnapshot room = gameRoomService.join(session, getRoomId(request));

                    ack(session, request.requestId(), Map.of(
                            "roomId", room.roomId()
                    ));

                    notifyRoom(room);
                }

                case "LEAVE_ROOM" -> {
                    LeaveResult room = gameRoomService.leave(session);

                    ack(session, request.requestId(), Map.of("left", true));

                    notifyRemaining(room);
                }

                case "ROOM_CHAT_MSG" -> {
                    // 所在 room
                    String content = objectMapper.treeToValue(
                            request.data(),
                            String.class
                    );

                    // 构建 msg
                    RoomChatMsg msg = new RoomChatMsg(
                            request.requestId(),
                            getUserId(session),
                            content,
                            Instant.now()
                    );

                    // 保存 msg 到 room
                    gameRoomService.handleChatMsg(session.getId(), getUserId(session), msg);

                    ack(session, request.requestId(), null);

                    // 房间广播聊天消息
                    broadcastChatMsg(gameRoomService.getSessionIds(gameRoomService.getPlayerRoomId(getUserId(session))), msg);
                }
            }
        } catch (BusinessException e) {
            wsSession.send(session, new WsResponse(
                    "ERROR",
                    request.requestId(),
                    Map.of(
                            "code", e.getErrorCode().getCode(),
                            "message", e.getErrorCode().getMessage()
                    )
            ));
        }
    }

    private String getRoomId(WsRequest request) {
        if (request.data() == null
                || !request.data().path("roomId").isTextual()) {
            throw new BusinessException(ErrorCode.INVALID_ROOM_ID);
        }

        return request.data().get("roomId").asText();
    }

    private void ack(WebSocketSession session, String requestId, Object data) throws IOException {
        wsSession.send(session, new WsResponse(
                "ACK",
                requestId,
                data
        ));
    }

    private void notifyRoom(RoomSnapshot room) {
       broadcast(room.sessionIds(), new WsResponse(
               "ROOM_UPDATED",
               null,
               Map.of(
                       "roomId", room.roomId(),
                       "members", room.playerIds()
               )
       ));
    }

    private void notifyRemaining(LeaveResult room) {
        broadcast(room.sessionIds(), new WsResponse(
                "ROOM_UPDATED",
                null,
                Map.of(
                        "roomId", room.roomId(),
                        "members", room.playerIds()
                )
        ));
    }

    private void broadcastChatMsg(Set<String> sessionIds, RoomChatMsg msg) {
        broadcast(sessionIds, new WsResponse(
                "ROOM_CHAT_MSG",
                null,
                msg
        ));
    }

    public void broadcastOnlineStatus(Set<String> sessionIds, Long playerId, boolean online, int onlineVersion) {
        broadcast(sessionIds, new WsResponse(
                "ROOM_ONLINE_STATUS",
                null,
                Map.of(
                        "playerId", playerId,
                        "online", online,
                        "onlineVersion", onlineVersion
                )
        ));
    }

//    public void sendChatMsgList(String sessionId) throws IOException {
//        wsSession.sendToSessionId(sessionId, new WsResponse(
//                "ROOM_CHAT_MSG_LIST",
//                null,
//                Map.of(
//                        "roomId", gameRoomService.getRoomId(sessionId),
//                        "chatMsgList", gameRoomService.getChatMsgList(sessionId)
//                )
//        ));
//    }

    private void broadcast(
            Set<String> sessionIds,
            WsResponse response) {

        for (String id : sessionIds) {
            try {
                wsSession.sendToSessionId(id, response);
            } catch (Exception e) {
                // 演示版：单个连接失败不影响其他玩家
                // 正式项目应记录日志和发送失败指标
            }
        }
    }

    public void onDisconnected(LeaveResult leaveResult) {
        if (leaveResult != null) {
            notifyRemaining(leaveResult);
        }
    }
}
