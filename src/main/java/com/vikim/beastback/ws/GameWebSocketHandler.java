package com.vikim.beastback.ws;

import com.vikim.beastback.common.UserAuthentication;
import com.vikim.beastback.gameroom.*;
import com.vikim.beastback.heartbeat.HeartbeatService;
import com.vikim.beastback.player.Player;
import com.vikim.beastback.player.PlayerConnectionService;
import com.vikim.beastback.player.PlayerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PongMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

// 管理 websocket 连接的生命周期
@Component
@Slf4j
@RequiredArgsConstructor
public class GameWebSocketHandler extends TextWebSocketHandler {

    private final WsSession wsSession;
    private final PlayerService playerService;
    private final GameMessageRouter messageRouter;
    private final RoomCommandHandler roomCommandHandler;
    private final HeartbeatService heartbeatService;
    private final GameRoomService gameRoomService;
    private final PlayerConnectionService playerConnectionService;

    @Override
    public void afterConnectionEstablished(
            @NonNull WebSocketSession session) throws Exception {

        Long userId = UserAuthentication.getUserIdByWsSession(session);

        log.info("🔗 与玩家 {} 建立连接 {}", userId, session.getId());

        // 保存该 ws 连接/会话
        wsSession.add(session);

        log.info("当前在线连接数 {}", wsSession.size());

        // 保存该 player
        ConnectionResult connectionResult = playerConnectionService.handleUserConnect(session);

        // 如果是重连连接
        if(connectionResult.exist()) {
            // 如果此时用户已经在线
            if(connectionResult.previousOnline()) {
                log.info("用户 {} 已经在线 {}", userId, session.getId());

                // 关闭当前连接，保证用户只有一个会话在线
                wsSession.preventSessionFromEstablishing(session.getId());
                return;
            }

            // --- 如果用户此时是离线的，则继续重连流程

            // 关闭旧连接
            if(connectionResult.previousSessionId() != null) {
                // 不应该因为旧连接关闭失败就让新连接初始化失败
                try {
                    wsSession.closeSession(connectionResult.previousSessionId());
                } catch (IOException e) {
                    log.warn("关闭旧 session {} 失败", connectionResult.previousSessionId(), e);
                }
            }

            // 响应客户端 sessionId
            wsSession.send(session, new WsResponse(
                    "CONNECTED",
                    null,
                    Map.of(
                            "sessionId", session.getId()
                    )
            ));

            // 为 session 开启心跳
            heartbeatService.schedule(session.getId(), userId);

            // 如果用户之前就在房间中
            RoomState roomState = gameRoomService.getRoomState(session);
            if(roomState != null) {
                try {
                    // 如果玩家之前就在房间中，则通知房间
                    roomCommandHandler.broadcastOnlineStatus(gameRoomService.getSessionIds(roomState.roomSnapshot().roomId()), userId, true, connectionResult.onlineVersion());

                    // 告诉用户 当前房间状态
                    wsSession.sendToSessionId(session.getId(), new WsResponse(
                            "BACK_TO_ROOM",
                            null,
                            roomState
                    ));
                } catch (IOException e) {
                    log.error("发送消息失败", e);

                    wsSession.closeSession(session.getId());
                }
            }
        }
        else {
            // 响应客户端 sessionId
            wsSession.send(session, new WsResponse(
                    "CONNECTED",
                    null,
                    Map.of(
                            "sessionId", session.getId()
                    )
            ));

            // 为 session 开启心跳
            heartbeatService.schedule(session.getId(), userId);
        }
    }

    // 客户端发送一条文本消息后，Spring 会调用这个方法处理
    @Override
    protected void handleTextMessage(
            @NonNull WebSocketSession session,
            TextMessage message) throws Exception {

        // 它返回消息文本。
        // 如果客户端发送 JSON，那么得到的也是一个 JSON 字符串
        log.info("✉️ 收到消息 {}", message.getPayload());

        messageRouter.route(session, message.getPayload());
    }

    // 心跳 PONG
    @Override
    protected void handlePongMessage (
            WebSocketSession session,
            @NonNull PongMessage message) throws Exception {
        Long userId = UserAuthentication.getUserIdByWsSession(session);

        log.info("💓 收到 PONG 来自玩家 {} 的连接 {}", userId, session.getId());

        // 响应定时器内收到 PONG
        // 清除响应超时定时器
        // 没有必要在收到 PONG 时更新 online 为 true + 通知房间，而是放到用户重新建立连接后做这两件事

        // 响应定时器外收到 PONG
        // 现在前两次超时后连接仍然存在
        // 第三次超时后 close 连接

        // 如果收到 session 的 PONG 时连接已经关闭，则 return
        if(!session.isOpen()) {
            return;
        }

        // 如果 session 与玩家的当前 session 不一样，则 return
        Player player =  playerService.get(userId);
        if(!session.getId().equals(player.getSessionId())) {
            return;
        }

        // 检查收到的 pong 是否是 当时 ping 对应的 pong
        ByteBuffer buffer = message.getPayload();

        if (buffer.remaining() == 16) {
            long high = buffer.getLong();
            long low = buffer.getLong();
            String roundId = new UUID(high, low).toString();

            // 清除响应超时定时器
            heartbeatService.clearTimeoutFuture(session.getId(), roundId);
        }
    }

    @Override
    public void afterConnectionClosed(
            WebSocketSession session,
            CloseStatus status) {
        // 连接关闭后调用，可以在这里清理连接相关的内存状态，例如：
        // 从在线会话集合中移除。
        // 更新玩家在线状态。
        // 通知房间其他玩家有人掉线。
        // 但注意：不应把每一次网络断开都立即认定为玩家主动退出游戏。正式游戏通常还要支持重连宽限期
        Long userId = UserAuthentication.getUserIdByWsSession(session);

        log.info("[afterConnectionClosed] user: {}, session: {}, code: {} reason: {}", userId, session.getId(), status.getCode(), status.getReason());

        try {
            if(wsSession.isRejectedSessionId(session.getId())) {
                log.info("已在线账号「重复登录」");
            }
            else if(Objects.equals(4001, status.getCode())) {
                log.info("客户端「退出登录」");
                LeaveRoomResult leaveRoomResult = playerConnectionService.handleNormalDisconnect(userId, session.getId());

                if(leaveRoomResult != null) {
                    roomCommandHandler.onDisconnected(leaveRoomResult, userId);
                }
            }
            else {
                log.info("客户端「断开连接」");
                AbnormalDisconnectResult result = playerConnectionService.handleAbnormalDisconnect(session);
                if(result != null) {
                    // 如果玩家在房间中，则通知房间：玩家已离线
                    roomCommandHandler.broadcastOnlineStatus(result.sessionIds(), userId, false, result.onlineVersion());
                }
            }
        } catch (RuntimeException e) {
            log.error("afterConnectionClosed 出错", e);
        } finally {
            // 移除 session 的心跳定时器
            heartbeatService.removeHeartbeat(session.getId());

            // 移除服务端保存的 session
            wsSession.remove(session.getId());

            log.info("当前在线连接数 {}", wsSession.size());
        }
    }

    @Override
    public void handleTransportError(
            WebSocketSession session,
            Throwable exception) throws Exception {
        // 发生底层通信异常时调用。
        // 例如网络发送异常、底层传输故障等。
        // 它不能代替上面的断开回调；这两个方法关注的事情不同，也不要假设每次断线都一定先经过错误回调。

        log.info("[handleTransportError] user: {}, session: {}, msg: {}", UserAuthentication.getUserIdByWsSession(session), session.getId(), exception.getMessage());

        if (session.isOpen()) {
            session.close(CloseStatus.SERVER_ERROR);
        }
    }
}
