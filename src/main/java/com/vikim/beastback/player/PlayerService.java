package com.vikim.beastback.player;

import com.vikim.beastback.ws.ConnectionResult;
import com.vikim.beastback.common.BusinessException;
import com.vikim.beastback.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
@RequiredArgsConstructor
@Slf4j
public class PlayerService {

    // userId -> Player 列表
    private final Map<Long, Player> players = new ConcurrentHashMap<>();

    public ConnectionResult save(Long userId, String sessionId){
        // 这里 AtomicBoolean 主要是为了从 Lambda 内部 向外传递结果，并不是为了额外保护 ConcurrentHashMap
        AtomicBoolean existed = new AtomicBoolean(false);
        AtomicBoolean previousOnline = new AtomicBoolean();

        // compute() 会对指定 Key 的更新操作 提供原子性保证（不要先检查 players.containsKey() 再 put）
        players.compute(userId, (id, player) -> {
            if(player == null) {
                // 是新连接，创建 player
                return new Player(userId, sessionId);
            }

            // 是重连连接
            existed.set(true);

            log.debug("player {} 之前就存在", player.getId());

            previousOnline.set(player.reconnect(sessionId));

            return player;
        });

        return new ConnectionResult(existed.get(), previousOnline.get());
    }

    public Player get(Long userId){
        return players.get(userId);
    }

    private Player getPlayer(Long userId) {
        Player player = players.get(userId);

        if(player == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        return player;
    }

    public PlayerSnapshot getSnapshot(Long userId) {
        Player player = players.get(userId);

        if(player == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        return player.getSnapshot();
    }

    public boolean markOffline(Long userId, String sessionId) {
        Player player = getPlayer(userId);
        return player.markOffline(sessionId);
    }

    public void removePlayer(Long userId) {
        players.remove(userId);
    }

    public void clearPlayerOfflineFuture(Long userId) {
        Player player = getPlayer(userId);
        player.clearOfflineFuture();
    }

    public void setPlayerOfflineFuture(Long userId, ScheduledFuture<?> offlineFuture) {
        Player player = getPlayer(userId);
        player.setOfflineFuture(offlineFuture);
    }

    public boolean getPlayerOnline(Long userId) {
        Player player = getPlayer(userId);
        return player.isOnline();
    }

    public String getPlayerSessionId(Long userId) {
        Player player = getPlayer(userId);
        return player.getSessionId();
    }
}
