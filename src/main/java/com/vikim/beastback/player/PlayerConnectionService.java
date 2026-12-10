package com.vikim.beastback.player;

import com.vikim.beastback.common.UserAuthentication;
import com.vikim.beastback.gameroom.GameRoomService;
import com.vikim.beastback.gameroom.RoomCommandHandler;
import com.vikim.beastback.gameroom.RoomSnapshot;
import com.vikim.beastback.ws.AbnormalDisconnectResult;
import com.vikim.beastback.ws.ConnectionResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;

@Slf4j
@RequiredArgsConstructor
@Component
public class PlayerConnectionService {

    private final PlayerService playerService;
    private final RoomCommandHandler roomCommandHandler;
    private final GameRoomService gameRoomService;
    private final TaskScheduler taskScheduler;

    private final Object lock = new Object();

    private Long getUserId(WebSocketSession session){
        return UserAuthentication.getUserId(session.getPrincipal());
    }

    public ConnectionResult handleUserConnect(WebSocketSession session) {
        synchronized (lock) {
            // 保存该 player
            return playerService.save(getUserId(session), session.getId());
        }
    }

    public RoomSnapshot handleNormalDisconnect(WebSocketSession session) {
        synchronized (lock) {
            Integer onlineVersion = playerService.markOffline(getUserId(session), session.getId());
            if(onlineVersion != null) {
                // 清除宽限期定时器
                playerService.clearPlayerOfflineFuture(getUserId(session));

                // 把玩家移出房间
                RoomSnapshot leaveResult = gameRoomService.disconnect(getUserId(session));

                // 移除 player
                playerService.removePlayer(getUserId(session));

                return leaveResult;
            }

            return null;
        }
    }

    public AbnormalDisconnectResult handleAbnormalDisconnect(WebSocketSession session) {
        synchronized (lock) {
            Integer onlineVersion = playerService.markOffline(getUserId(session), session.getId());
            if(onlineVersion != null) {
                log.info("⏰ 为用户 {} 开始宽限期定时器", getUserId(session));

                // 宽限期定时器 id，用于到期时检查
                String id = UUID.randomUUID().toString();

                Instant offlineLimit = Instant.now().plusSeconds(60);
                ScheduledFuture<?> offlineFuture = taskScheduler.schedule(()->{
                    // 宽限期定时器到了
                    RoomSnapshot leaveResult = handleOfflineFutureReach(session, id);
                    if(leaveResult != null) {
                        roomCommandHandler.onDisconnected(leaveResult);
                    }
                }, offlineLimit);
                playerService.setPlayerOfflineFuture(getUserId(session), offlineFuture, id);

                if(gameRoomService.isPlayerInRoom(getUserId(session))) {
                    // 如果玩家在房间中，则通知房间
                    Set<String> sessionIds = gameRoomService.getSessionIds(gameRoomService.getPlayerRoomId(getUserId(session)));
                    return new AbnormalDisconnectResult(sessionIds, onlineVersion);
                }
            }

            return null;
        }
    }

    private RoomSnapshot handleOfflineFutureReach(WebSocketSession session, String id) {
        synchronized (lock) {
            RoomSnapshot leaveResult = null;

            if(playerService.hasPlayer(getUserId(session))) {
                // 运行结束后，置为 null
                boolean sameId = playerService.setPlayerOfflineFuture(getUserId(session), null, id);
                if(sameId){
                    log.info("⏰ 用户 {} 的宽限期定时器到了", getUserId(session));

                    // 如果用户达到重连宽限期，才把玩家移出房间
                    leaveResult = gameRoomService.disconnect(getUserId(session));

                    // 移除 player
                    playerService.removePlayer(getUserId(session));
                }
            }

            return leaveResult;
        }
    }
}
