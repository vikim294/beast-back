package com.vikim.beastback.ws;

import com.vikim.beastback.common.UserAuthentication;
import com.vikim.beastback.gameroom.GameRoomService;
import com.vikim.beastback.gameroom.RoomCommandHandler;
import com.vikim.beastback.gameroom.RoomRecoveryResult;
import com.vikim.beastback.heartbeat.HeartbeatService;
import com.vikim.beastback.player.Player;
import com.vikim.beastback.player.PlayerService;
import com.vikim.beastback.player.PlayerSnapshot;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PongMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;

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
    private final TaskScheduler taskScheduler;


    private Long getUserId(WebSocketSession session){
        return UserAuthentication.getUserId(session.getPrincipal());
    }

    @Override
    public void afterConnectionEstablished(
            @NonNull WebSocketSession session) throws Exception {

        log.info("🔗 与玩家 {} 建立连接 {}", getUserId(session), session.getId());

        // 保存该 ws 连接/会话
        wsSession.add(session);

        // 响应客户端 sessionId
        wsSession.send(session, new WsResponse(
                "CONNECTED",
                null,
                Map.of(
                        "sessionId", session.getId()
                )
        ));

        // 保存该 player
        ConnectionResult connectionResult = playerService.save(getUserId(session), session.getId());
        boolean exist = connectionResult.exist();

        // 如果是重连连接
        if(exist) {
            // 如果用户之前就在房间中，更新 sessionId
            RoomRecoveryResult roomRecoveryResult = gameRoomService.recoverIfIsMember(getUserId(session), session.getId());

            if(roomRecoveryResult == null) {
                return;
            }

            try {
                // 如果玩家之前就在房间中，则通知房间
                roomCommandHandler.broadcastOnlineStatus(gameRoomService.getSessionIdsInRoom(session.getId()), getUserId(session), true);

                // 告诉用户“重新加入房间成功”
                wsSession.sendToSessionId(session.getId(), new WsResponse(
                        "ROOM_UPDATED",
                        null,
                        Map.of(
                                "roomId", roomRecoveryResult.roomId(),
                                "members", roomRecoveryResult.memberIds()
                        )
                ));
            } catch (IOException e) {
                log.error("给新 ws 会话发送消息失败", e);

                wsSession.closeSession(session.getId());
            }
        }

        // 开启心跳
        heartbeatService.schedule(session.getId(), getUserId(session));

        log.info("当前在线连接数 {}", wsSession.size());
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
        // 此时连接已经 close
        // 什么都不做

        // 如果收到 session 的 PONG 时连接已经关闭，则 return
        if(!session.isOpen()) {
            return;
        }

        // 如果 session 与玩家的当前 session 不一样，则 return
        Player player =  playerService.get(getUserId(session));
        if(!session.getId().equals(player.getSessionId())) {
            return;
        }

        // 清除响应超时定时器
        heartbeatService.clearTimeoutFuture(session.getId());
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

        PlayerSnapshot playerSnapshot = playerService.getSnapshot(getUserId(session));

        log.info("[afterConnectionClosed] user: {}, session: {}, code: {} reason: {}", playerSnapshot.id(), session.getId(), status.getCode(), status.getReason());

        if(status.getCode() == 1000) {
            log.info("客户端「主动」断开连接");
            boolean done = playerService.markOffline(playerSnapshot.id(), session.getId());
            if(!done) return;

            // 清除宽限期定时器
            playerService.clearPlayerOfflineFuture(playerSnapshot.id());

            // 在房间则移出玩家
            if(gameRoomService.isPlayerInRoom(playerSnapshot.id())) {
                roomCommandHandler.onDisconnected(session.getId(), playerSnapshot.id());
            }

            // 移除 player
            playerService.removePlayer(playerSnapshot.id());
        }
        else  {
            log.info("客户端「非主动」断开连接");
            boolean done = playerService.markOffline(playerSnapshot.id(), session.getId());
            if(!done) return;

            if(gameRoomService.isPlayerInRoom(playerSnapshot.id())) {
                // 如果玩家在房间中，则通知房间
                roomCommandHandler.broadcastOnlineStatus(gameRoomService.getSessionIdsInRoom(session.getId()), playerSnapshot.id(), false);
            }

            // 开始宽限期定时器
            log.info("⏰ 为用户 {} 开始宽限期定时器", playerSnapshot.id());
            Instant offlineLimit = Instant.now().plusSeconds(60);
            ScheduledFuture<?> offlineFuture = taskScheduler.schedule(()->{
                log.info("⏰ 用户 {} 的宽限期定时器到了", playerSnapshot.id());
                // 运行结束后，置为 null
                playerService.setPlayerOfflineFuture(playerSnapshot.id(), null);

                // 用户仍不在线
                if(!playerService.getPlayerOnline(playerSnapshot.id())) {
                    log.info("📅 玩家 {} 的宽限期到了", playerSnapshot.id());

                    if(gameRoomService.isPlayerInRoom(playerSnapshot.id())) {
                        // 如果用户达到重连宽限期，才把玩家移出房间
                        log.info("🚪 player {} 被踢出房间 {}", playerSnapshot.id(), gameRoomService.getPlayerRoomId(playerSnapshot.id()));

                        roomCommandHandler.onDisconnected(session.getId(), playerSnapshot.id());
                    }
                }
            }, offlineLimit);
            playerService.setPlayerOfflineFuture(playerSnapshot.id(), offlineFuture);
        }

        // 移除心跳定时器
        heartbeatService.removeHeartbeat(session.getId());

        // 移除服务端保存的 session
        wsSession.remove(session.getId());

        log.info("当前在线连接数 {}", wsSession.size());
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
