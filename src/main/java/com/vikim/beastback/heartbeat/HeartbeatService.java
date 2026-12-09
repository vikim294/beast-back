package com.vikim.beastback.heartbeat;

import com.vikim.beastback.player.PlayerService;
import com.vikim.beastback.ws.WsSession;
import com.vikim.beastback.player.Player;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

@Component
@Slf4j
@RequiredArgsConstructor
public class HeartbeatService {

    private final TaskScheduler taskScheduler;
    private final WsSession wsSession;
    private final PlayerService playerService;

    // sessionId -> Heartbeat
    private final Map<String, Heartbeat> sessionToHeartbeatMap = new ConcurrentHashMap<>();

    public void schedule(String sessionId, Long userId){
        Heartbeat heartbeat = new Heartbeat();

        // 该 session 的心跳数据保存到 sessionToHeartbeatMap
        Heartbeat existing = sessionToHeartbeatMap.putIfAbsent(sessionId, heartbeat);
        if (existing != null) {
            // 说明之前已经存在了
            return;
        }

        // 根据 session 获取 player
        Player player = playerService.get(userId);

        // 心跳定时器，每 10s：发送一个 PING 然后开启一个 5s 响应超时定时器
        ScheduledFuture<?> pingFuture = taskScheduler.scheduleAtFixedRate(
                () -> {
                    if(!wsSession.isSessionOpen(sessionId)) {
                        return;
                    }

                    if(player.getOfflineFuture() != null) {
                        // 宽限期定时器存在时，不再开启响应超时定时器
                        return;
                    }

                    // --- 先开启一个 5s 响应超时定时器
                    Instant pongLimit = Instant.now().plusSeconds(5);
                    String roundId = heartbeat.setRoundId();
                    ScheduledFuture<?> timeoutFuture = taskScheduler.schedule(() -> {
                        // --- 玩家的连接 5s 内没有响应 PING
                        log.info("⛓️‍💥 玩家 {} 未及时响应 PING", player.getId());

                        boolean reachLimit = heartbeat.handlePongTimeout(roundId);
                        if(reachLimit) {
                            log.info("⛓️‍💥 玩家 {} “掉线”了", player.getId());

                            // 关闭连接
                            closeSession(sessionId);
                        }
                    }, pongLimit);
                    heartbeat.setTimeoutFuture(timeoutFuture);

                    try {
                        // --- 再发送 PING，避免在发送 PING 后 开启超时定时器之前 收到 PONG，但超时定时器已被开启
                        wsSession.sendPingToSessionId(sessionId, roundId);
                    } catch (IOException e) {
                        log.error("服务端发送 PING 到 session {} 失败", sessionId, e);

                        // 关闭连接
                        closeSession(sessionId);
                    }
                },
                Duration.ofSeconds(10)
        );
        heartbeat.setPingFuture(pingFuture);
    }

    public void clearTimeoutFuture(String sessionId, String roundId){
        Heartbeat heartbeat = sessionToHeartbeatMap.get(sessionId);
        if(heartbeat == null) return;
        heartbeat.clearTimeoutFuture(roundId);
    }

    private void closeSession(String sessionId){
        try {
            wsSession.closeSession(sessionId);
        } catch (IOException e) {
            log.warn("关闭 ws 会话失败", e);
        }
    }

    public void removeHeartbeat(String sessionId) {
        // 清理 map
        Heartbeat heartbeat = sessionToHeartbeatMap.remove(sessionId);
        if(heartbeat != null) {
            // clear 定时器
            heartbeat.clearAll();
        }
    }
}
