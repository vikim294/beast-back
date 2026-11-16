package com.vikim.beastback.gameroom;

import com.vikim.beastback.GameRoomService;
import com.vikim.beastback.WsRequest;
import com.vikim.beastback.WsResponse;
import com.vikim.beastback.WsSession;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.List;
import java.util.Map;

// 接收创建、加入、退出房间的命令 然后调用 GameRoomService 进行实际的房间操作
// 此外，回复 ACK 或 ERROR 消息，广播房间成员变化的消息
@Component
@RequiredArgsConstructor
public class RoomCommandHandler {

    private final GameRoomService gameRoomService;
    private final WsSession wsSession;

    public void handle(WebSocketSession session, WsRequest request) throws IOException {

        try {
            switch (request.type()) {
                case "CREATE_ROOM" -> {
                    RoomSnapshot room = gameRoomService.create(session.getId());

                    ack(session, request.requestId(), Map.of("roomId", room.roomId()));

                    notifyRoom(room);
                }

                case "JOIN_ROOM" -> {
                    RoomSnapshot room = gameRoomService.join(session.getId(), getRoomId(request));

                    ack(session, request.requestId(), Map.of("roomId", room.roomId()));

                    notifyRoom(room);
                }

                case "LEAVE_ROOM" -> {
                    LeaveResult room = gameRoomService.leave(session.getId());

                    ack(session, request.requestId(), Map.of("left", true));

                    notifyRemaining(room);
                }
            }
        } catch (RoomException e) {
            wsSession.send(session, new WsResponse(
                    "ERROR",
                    request.requestId(),
                    Map.of("code", e.code())
            ));
        }
    }

    private String getRoomId(WsRequest request) {
        if (request.data() == null
                || !request.data().path("roomId").isTextual()) {
            throw new RoomException("INVALID_ROOM_ID");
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
       broadcast(room.memberIds(), new WsResponse(
               "ROOM_UPDATED",
               null,
               Map.of(
                       "roomId", room.roomId(),
                       "members", room.memberIds()
               )
       ));
    }

    private void notifyRemaining(LeaveResult room) {
        broadcast(room.remainingIds(), new WsResponse(
                "ROOM_UPDATED",
                null,
                Map.of(
                        "roomId", room.roomId(),
                        "members", room.remainingIds()
                )
        ));
    }

    private void broadcast(
            List<String> memberIds,
            WsResponse response) {

        for (String id : memberIds) {
            try {
                wsSession.sendToSessionId(id, response);
            } catch (Exception e) {
                // 演示版：单个连接失败不影响其他玩家
                // 正式项目应记录日志和发送失败指标
            }
        }
    }

    public void onDisconnected(String sessionId) {
        LeaveResult result = gameRoomService.disconnect(sessionId);

        if (result != null) {
            notifyRemaining(result);
        }
    }
}
