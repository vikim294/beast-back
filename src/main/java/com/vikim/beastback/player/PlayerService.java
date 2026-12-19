package com.vikim.beastback.player;

import com.vikim.beastback.ws.ConnectionResult;
import com.vikim.beastback.common.BusinessException;
import com.vikim.beastback.common.ErrorCode;
import com.vikim.beastback.user.UserResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

@Component
@RequiredArgsConstructor
@Slf4j
public class PlayerService {

    // userId -> Player 列表
    private final Map<Long, Player> players = new ConcurrentHashMap<>();

    public ConnectionResult save(UserResponse user, String sessionId){
        Long userId = user.id();
        // 这里 AtomicBoolean 主要是为了从 Lambda 内部 向外传递结果，并不是为了额外保护 ConcurrentHashMap
        AtomicBoolean existed = new AtomicBoolean(false);
        AtomicReference<PlayerSnapshot> previous = new AtomicReference<>();

        // compute() 会对指定 Key 的更新操作 提供原子性保证（不要先检查 members.containsKey() 再 put）
        players.compute(userId, (id, player) -> {
            if(player == null) {
                // 是新连接，创建 player
                return new Player(userId, sessionId, user.username(), user.gender());
            }

            // 是重连连接
            existed.set(true);

            log.debug("player {} 之前就存在", player.getId());

            previous.set(player.reconnect(sessionId, user.username(), user.gender()));

            return player;
        });

        return new ConnectionResult(
                existed.get(),
                previous.get() != null ? previous.get().sessionId() : null,
                previous.get() != null && previous.get().online(),
                previous.get() != null ? previous.get().onlineVersion() + 1 : 0
        );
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

    public Integer markOffline(Long userId, String sessionId) {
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

    public boolean setPlayerOfflineFuture(Long userId, ScheduledFuture<?> offlineFuture, String id) {
        Player player = getPlayer(userId);
        return player.setOfflineFuture(offlineFuture, id);
    }

    public String getPlayerSessionId(Long userId) {
        Player player = getPlayer(userId);
        return player.getSessionId();
    }

    public boolean hasPlayer(Long userId){
        return players.containsKey(userId);
    }
}
