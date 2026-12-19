package com.vikim.beastback.player;

import com.vikim.beastback.common.UserAuthentication;
import com.vikim.beastback.gameroom.GameRoomService;
import com.vikim.beastback.gameroom.LeaveRoomResult;
import com.vikim.beastback.gameroom.RoomCommandHandler;
import com.vikim.beastback.user.UserResponse;
import com.vikim.beastback.user.UserService;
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
    private final UserService userService;
    private final RoomCommandHandler roomCommandHandler;
    private final GameRoomService gameRoomService;
    private final TaskScheduler taskScheduler;

    private final Object lock = new Object();

    public ConnectionResult handleUserConnect(WebSocketSession session) {
        Long userId = UserAuthentication.getUserIdByWsSession(session);
        UserResponse user = userService.getById(userId);
        synchronized (lock) {
            return playerService.save(user, session.getId());
        }
    }

    public LeaveRoomResult handleNormalDisconnect(Long userId, String sessionId) {
        synchronized (lock) {
            Integer onlineVersion = playerService.markOffline(userId, sessionId);
            if(onlineVersion != null) {
                // 清除宽限期定时器
                playerService.clearPlayerOfflineFuture(userId);

                // 把玩家移出房间
                LeaveRoomResult leaveResult = gameRoomService.disconnect(userId);

                // 移除 player
                playerService.removePlayer(userId);

                return leaveResult;
            }

            return null;
        }
    }

    public AbnormalDisconnectResult handleAbnormalDisconnect(WebSocketSession session) {
        synchronized (lock) {
            Long userId = UserAuthentication.getUserIdByWsSession(session);
            Integer onlineVersion = playerService.markOffline(userId, session.getId());
            if(onlineVersion != null) {
                log.info("⏰ 为用户 {} 开始宽限期定时器", userId);

                // 宽限期定时器 id，用于到期时检查
                String id = UUID.randomUUID().toString();

                Instant offlineLimit = Instant.now().plusSeconds(60);
                ScheduledFuture<?> offlineFuture = taskScheduler.schedule(()->{
                    // 宽限期定时器到了
                    LeaveRoomResult leaveResult = handleOfflineFutureReach(session, id);
                    if(leaveResult != null) {
                        roomCommandHandler.onDisconnected(leaveResult, userId);
                    }
                }, offlineLimit);
                playerService.setPlayerOfflineFuture(userId, offlineFuture, id);

                if(gameRoomService.isPlayerInRoom(userId)) {
                    // 如果玩家在房间中，则通知房间
                    Set<String> sessionIds = gameRoomService.getSessionIds(gameRoomService.getPlayerRoomId(userId));
                    return new AbnormalDisconnectResult(sessionIds, onlineVersion);
                }
            }

            return null;
        }
    }

    private LeaveRoomResult handleOfflineFutureReach(WebSocketSession session, String id) {
        synchronized (lock) {
            Long userId = UserAuthentication.getUserIdByWsSession(session);
            LeaveRoomResult leaveResult = null;

            if(playerService.hasPlayer(userId)) {
                // 运行结束后，置为 null
                boolean sameId = playerService.setPlayerOfflineFuture(userId, null, id);
                if(sameId){
                    log.info("⏰ 用户 {} 的宽限期定时器到了", userId);

                    // 如果用户达到重连宽限期，才把玩家移出房间
                    leaveResult = gameRoomService.disconnect(userId);

                    // 移除 player
                    playerService.removePlayer(userId);
                }
            }

            return leaveResult;
        }
    }
}
