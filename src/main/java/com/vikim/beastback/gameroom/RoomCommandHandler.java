package com.vikim.beastback.gameroom;

import com.vikim.beastback.card.MoveCardMsg;
import com.vikim.beastback.card.Position;
import com.vikim.beastback.ws.WsRequest;
import com.vikim.beastback.ws.WsResponse;
import com.vikim.beastback.ws.WsSession;
import com.vikim.beastback.common.BusinessException;
import com.vikim.beastback.common.ErrorCode;
import com.vikim.beastback.common.UserAuthentication;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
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
    private final Validator validator;

    public void handle(WebSocketSession session, WsRequest request) throws IOException {
        try {
            switch (request.type()) {
                case "CREATE_ROOM" -> {
                    RoomSnapshot room = gameRoomService.create(session);

                    ack(
                            session,
                            request.requestId(),
                            Map.of(
                                    "roomId", room.roomId(),
                                    "members", room.members()
                            )
                    );

                    notifyRoom(room);
                }

                case "JOIN_ROOM" -> {
                    RoomSnapshot room = gameRoomService.join(session, getRoomId(request));

                    ack(
                            session,
                            request.requestId(),
                            Map.of(
                                    "roomId", room.roomId(),
                                    "members", room.members()
                            )
                    );

                    notifyRoom(room);
                }

                case "LEAVE_ROOM" -> {
                    LeaveRoomResult leaveRoomResult = gameRoomService.leave(session);

                    ack(session, request.requestId(), Map.of("left", true));

                    notifyRoom(leaveRoomResult.roomSnapshot());

                    if(leaveRoomResult.gameStarted()) {
                        // 如果比赛已经开始，离开房间则比赛要终止、广播 GAME_OVER
                        broadcastGameOver(
                                leaveRoomResult.roomSnapshot().sessionIds(),
                                new GameOverMsg(
                                        leaveRoomResult.roomSnapshot(),
                                        new GameResult(GameResultType.SETTLED, UserAuthentication.getUserIdByWsSession(session))
                                )
                        );
                    }
                }

                case "PLAYER_PREPARE", "PLAYER_CANCEL_PREPARE" -> {
                    boolean prepared = "PLAYER_PREPARE".equals(request.type());

                    RoomState roomState = gameRoomService.togglePlayerPrepared(session, prepared);

                    if(roomState.gameStateSnapshot() != null) {
                        // 游戏开始，广播 GAME_STATE 消息
                        broadcastGameState(
                                roomState.roomSnapshot().sessionIds(),
                                roomState.gameStateSnapshot()
                        );
                    } else {
                        // 更新玩家的准备状态
                        notifyRoom(roomState.roomSnapshot());
                    }
                }

                case "ROOM_CHAT_MSG" -> {
                    Long userId = UserAuthentication.getUserIdByWsSession(session);

                    // 直接检查 data 类型是否为 text，再用 asText 取字符串，
                    // 而不是用 objectMapper.treeToValue + String.class，避免数字、布尔值被转换成聊天文本
                    if (request.data() == null || !request.data().isTextual()) {
                        throw new BusinessException(ErrorCode.INVALID_ROOM_CHAT_MSG);
                    }

                    String content = request.data().asText();
                    if (content.length() > 1000) {
                        throw new BusinessException(ErrorCode.ROOM_CHAT_MSG_TOO_LONG);
                    }

                    // 构建 msg
                    RoomChatMsg msg = new RoomChatMsg(
                            request.requestId(),
                            userId,
                            content,
                            Instant.now()
                    );

                    // 保存 msg 到 room
                    Set<String> sessionIds = gameRoomService.handleChatMsg(session.getId(), userId, msg);

                    ack(session, request.requestId(), null);

                    // 房间广播聊天消息
                    broadcastChatMsg(sessionIds, msg);
                }

                case "REVEAL_CARD" -> {
                    // Json 节点
                    JsonNode data = request.data();

                    if (data == null || !data.isObject()) {
                        throw new BusinessException(ErrorCode.INVALID_REQUEST_DATA);
                    }

                    // 转换前，先分别检查 x、y 是否为整数
                    checkPositionData(request.data());

                    Position position;

                    try {
                        position = objectMapper.treeToValue(data, Position.class);
                    } catch (JacksonException e) {
                        throw new BusinessException(ErrorCode.INVALID_POSITION_DATA);
                    }

                    if (!validator.validate(position).isEmpty()) {
                        throw new BusinessException(ErrorCode.INVALID_POSITION);
                    }

                    RoomState roomState = gameRoomService.revealCard(session, position);

                    broadcastGameState(
                            roomState.roomSnapshot().sessionIds(),
                            roomState.gameStateSnapshot()
                    );
                }

                case "MOVE_CARD" -> {
                    if (request.data() == null || !request.data().isObject()) {
                        throw new BusinessException(ErrorCode.INVALID_REQUEST_DATA);
                    }

                    // 转换前，先分别检查 x、y 是否为整数
                    // path() 在字段缺失时返回 a "missing node" (node that returns true for isMissingNode)
                    checkPositionData(request.data().path("sourcePosition"));
                    checkPositionData(request.data().path("targetPosition"));

                    MoveCardMsg moveCardMsg;

                    try {
                        // 解析请求消息
                        moveCardMsg = objectMapper.treeToValue(
                                request.data(),
                                MoveCardMsg.class
                        );
                    } catch (JacksonException e) {
                        throw new BusinessException(ErrorCode.INVALID_POSITION_DATA);
                    }

                    if (!validator.validate(moveCardMsg).isEmpty()) {
                        throw new BusinessException(ErrorCode.INVALID_POSITION);
                    }

                    RoomState roomState = gameRoomService.moveCard(session, moveCardMsg.sourcePosition(), moveCardMsg.targetPosition());

                    switch (roomState.gameResult().type()) {
                        case PENDING -> {
                            broadcastGameState(
                                    roomState.roomSnapshot().sessionIds(),
                                    roomState.gameStateSnapshot()
                            );
                        }

                        case SAME, SETTLED -> {
                            broadcastGameOver(
                                    roomState.roomSnapshot().sessionIds(),
                                    new GameOverMsg(
                                            roomState.roomSnapshot(),
                                            roomState.gameResult()
                                    )
                            );
                        }
                    }
                }

                case "SURRENDER" -> {
                    RoomState roomState = gameRoomService.surrender(session);

                    if(GameResultType.SETTLED.equals(roomState.gameResult().type())) {
                        broadcastGameOver(
                                roomState.roomSnapshot().sessionIds(),
                                new GameOverMsg(
                                        roomState.roomSnapshot(),
                                        roomState.gameResult()
                                )
                        );
                    }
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

    // 1 能通过类型检查，1.0、1.9、"1"、null 和缺少字段都会被拒绝
    private void checkPositionData(JsonNode data){
        if (!data.path("x").isIntegralNumber() || !data.path("y").isIntegralNumber()) {
            throw new BusinessException(ErrorCode.INVALID_POSITION_DATA);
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
                       "members", room.members()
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

    public void onDisconnected(LeaveRoomResult leaveRoomResult, Long playerId) {
        if (leaveRoomResult != null) {
            notifyRoom(leaveRoomResult.roomSnapshot());

            if(leaveRoomResult.gameStarted()) {
                // 如果比赛已经开始，离开房间则比赛要终止、广播 GAME_OVER
                broadcastGameOver(
                        leaveRoomResult.roomSnapshot().sessionIds(),
                        new GameOverMsg(
                                leaveRoomResult.roomSnapshot(),
                                new GameResult(GameResultType.SETTLED, playerId)
                        )
                );
            }
        }
    }

    private void broadcastGameState(
            Set<String> sessionIds,
            GameStateSnapshot gameStateSnapshot
    ) {
        broadcast(sessionIds, new WsResponse(
                "GAME_STATE",
                null,
                gameStateSnapshot
        ));
    }

    private void broadcastGameOver(
            Set<String> sessionIds,
            GameOverMsg gameOverMsg
    ) {
        broadcast(sessionIds, new WsResponse(
                "GAME_OVER",
                null,
                gameOverMsg
        ));
    }
}
