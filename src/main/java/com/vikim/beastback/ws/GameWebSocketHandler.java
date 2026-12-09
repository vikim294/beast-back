package com.vikim.beastback.ws;

import com.vikim.beastback.common.UserAuthentication;
import com.vikim.beastback.gameroom.GameRoomService;
import com.vikim.beastback.gameroom.LeaveResult;
import com.vikim.beastback.gameroom.RoomCommandHandler;
import com.vikim.beastback.gameroom.RoomSnapshot;
import com.vikim.beastback.heartbeat.HeartbeatService;
import com.vikim.beastback.player.Player;
import com.vikim.beastback.player.PlayerConnectionService;
import com.vikim.beastback.player.PlayerService;
import com.vikim.beastback.player.PlayerSnapshot;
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

    private Long getUserId(WebSocketSession session){
        return UserAuthentication.getUserId(session.getPrincipal());
    }

    // todo 同一个账号不能多端登录（在登录流程中处理，不在 ws 处理）
    @Override
    public void afterConnectionEstablished(
            @NonNull WebSocketSession session) throws Exception {

        log.info("🔗 与玩家 {} 建立连接 {}", getUserId(session), session.getId());

        // 保存该 ws 连接/会话
        wsSession.add(session);

        log.info("当前在线连接数 {}", wsSession.size());

        // 响应客户端 sessionId
        wsSession.send(session, new WsResponse(
                "CONNECTED",
                null,
                Map.of(
                        "sessionId", session.getId()
                )
        ));

        // 保存该 player
        ConnectionResult connectionResult = playerConnectionService.handleUserConnect(session);

        // 为 session 开启心跳
        heartbeatService.schedule(session.getId(), getUserId(session));

        // 如果是重连连接
        if(connectionResult.exist()) {
            // 关闭旧连接
            if(connectionResult.previousSessionId() != null) {
                // 不应该因为旧连接关闭失败就让新连接初始化失败
                try {
                    wsSession.closeSession(connectionResult.previousSessionId());
                } catch (IOException e) {
                    log.warn("关闭旧 session {} 失败", connectionResult.previousSessionId(), e);
                }
            }

            // 如果用户之前就在房间中
            RoomSnapshot roomSnapshot = gameRoomService.getRoomSnapshot(getUserId(session));
            if(roomSnapshot != null) {
                try {
                    // 如果玩家之前就在房间中，则通知房间
                    roomCommandHandler.broadcastOnlineStatus(gameRoomService.getSessionIds(roomSnapshot.roomId()), getUserId(session), true, connectionResult.onlineVersion());

                    // 告诉用户“重新加入房间成功”
                    wsSession.sendToSessionId(session.getId(), new WsResponse(
                            "ROOM_UPDATED",
                            null,
                            Map.of(
                                    "roomId", roomSnapshot.roomId(),
                                    "members", roomSnapshot.playerIds()
                            )
                    ));
                } catch (IOException e) {
                    log.error("发送消息失败", e);

                    wsSession.closeSession(session.getId());
                }
            }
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
    protected void handlePongMessage(
            WebSocketSession session,
            @NonNull PongMessage message) throws Exception {
        log.info("💓 收到 PONG 来自玩家 {} 的连接 {}", UserAuthentication.getUserId(session.getPrincipal()), session.getId());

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
        Player player =  playerService.get(getUserId(session));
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

        try {
            PlayerSnapshot playerSnapshot = playerService.getSnapshot(getUserId(session));

            log.info("[afterConnectionClosed] user: {}, session: {}, code: {} reason: {}", playerSnapshot.id(), session.getId(), status.getCode(), status.getReason());

            // todo 换成“玩家主动退出登录”，而不是状态码为 1000 就等于玩家主动断开
            if(status.getCode() == 1000) {
                log.info("客户端「主动」断开连接");
                LeaveResult leaveResult = playerConnectionService.handleNormalDisconnect(session);

                if(leaveResult != null) {
                    roomCommandHandler.onDisconnected(leaveResult);
                }
            }
            else  {
                log.info("客户端「非主动」断开连接");
                AbnormalDisconnectResult result = playerConnectionService.handleAbnormalDisconnect(session);
                if(result != null) {
                    // 如果玩家在房间中，则通知房间：玩家已离线
                    roomCommandHandler.broadcastOnlineStatus(result.sessionIds(), getUserId(session), false, result.onlineVersion());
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

        log.info("[handleTransportError] user: {}, session: {}, msg: {}", getUserId(session), session.getId(), exception.getMessage());

        if (session.isOpen()) {
            session.close(CloseStatus.SERVER_ERROR);
        }
    }
}
