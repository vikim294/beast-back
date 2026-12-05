package com.vikim.beastback.gameroom;

import com.vikim.beastback.player.PlayerService;
import com.vikim.beastback.common.BusinessException;
import com.vikim.beastback.common.ErrorCode;
import com.vikim.beastback.common.UserAuthentication;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

import java.util.*;

// 管理房间的创建、加入、离开
// 不负责 ws 消息的发送
@Component
@RequiredArgsConstructor
public class GameRoomService {

    // roomId -> GameRoom
    private final Map<String, GameRoom> rooms =
            new HashMap<>();

    // sessionId -> roomId
    private final Map<String, String> sessionToRoom =
            new HashMap<>();

    // playerId -> roomId
    private final Map<Long, String> playerIdToRoomId =
            new HashMap<>();

    // 统一保护上面的 Map
    private final Object lock = new Object();

    private final PlayerService playerService;

    private Long getUserId(WebSocketSession session){
        return UserAuthentication.getUserId(session.getPrincipal());
    }

    // 创建房间
    public RoomSnapshot create(WebSocketSession session) {
        synchronized (lock) {
            ensureNotInRoom(session.getId());

            GameRoom gameRoom = new GameRoom(getUserId(session));
            rooms.put(gameRoom.getId(), gameRoom);
            sessionToRoom.put(session.getId(), gameRoom.getId());
            playerIdToRoomId.put(getUserId(session), gameRoom.getId());

            return snapshot(gameRoom);
        }
    }

    // 确保在 lock 中调用
    private void ensureNotInRoom(String sessionId) {
        if (sessionToRoom.containsKey(sessionId)) {
            throw new BusinessException(ErrorCode.ALREADY_IN_ROOM);
        }
    }

    private RoomSnapshot snapshot(GameRoom gameRoom) {
        return new RoomSnapshot(gameRoom.getId(), gameRoom.getPlayerIds(), getSessionIds(gameRoom.getId()), gameRoom.getChatMsgList());
    }

    // 加入房间
    public RoomSnapshot join(
            WebSocketSession session,
            String roomId) {

        synchronized (lock) {
            ensureNotInRoom(session.getId());

            if (roomId == null || roomId.isBlank()) {
                throw new BusinessException(ErrorCode.INVALID_ROOM_ID);
            }

            GameRoom gameRoom = getRoomById(roomId);

            if (gameRoom.getPlayerNum() >= 2) {
                throw new BusinessException(ErrorCode.ROOM_FULL);
            }

            gameRoom.join(getUserId(session));
            sessionToRoom.put(session.getId(), roomId);
            playerIdToRoomId.put(getUserId(session), roomId);

            return snapshot(gameRoom);
        }
    }

    // 玩家主动离开房间
    public LeaveResult leave(WebSocketSession session) {
        synchronized (lock) {
            if (!sessionToRoom.containsKey(session.getId())) {
                throw new BusinessException(ErrorCode.NOT_IN_ROOM);
            }

            return removeMember(session.getId(), getUserId(session));
        }
    }

    private LeaveResult removeMember(String sessionId, Long userId) {
        // 仅在已获得 lock 后调用

        String roomId = sessionToRoom.remove(sessionId);
        GameRoom gameRoom = rooms.get(roomId);
        gameRoom.leave(userId);
        playerIdToRoomId.remove(userId);

        Set<Long> remaining = Set.copyOf(gameRoom.getPlayerIds());

        if (remaining.isEmpty()) {
            rooms.remove(roomId);
            return new LeaveResult(gameRoom.getId(), Set.of(), Set.of());
        }

        return new LeaveResult(gameRoom.getId(), remaining, Set.copyOf(getSessionIds(gameRoom.getId())));
    }

    // 如果用户之前就在房间中，更新 sessionId
    public RoomRecoveryResult recoverIfIsMember(Long userId, String sessionId) {
        synchronized (lock) {
            String roomId = playerIdToRoomId.get(userId);

            // 用户之前不在房间中
            if(roomId == null) {
                return null;
            }

            // 更新 sessionToRoom
            sessionToRoom.put(sessionId, roomId);

            GameRoom room = rooms.get(roomId);

            return new RoomRecoveryResult(room.getId(), room.getPlayerIds());
        }
    }

    // 断线时被动清理
    public LeaveResult disconnect(String sessionId, Long userId) {
        synchronized (lock) {
            if (!sessionToRoom.containsKey(sessionId)) {
                return null;
            }

            return removeMember(sessionId, userId);
        }
    }

    private GameRoom getRoomById(String roomId) {
        GameRoom room = rooms.get(roomId);

        if(room == null) {
            throw new BusinessException(ErrorCode.ROOM_NOT_FOUND);
        }

        return room;
    }

    private GameRoom getRoom(String sessionId) {
        synchronized (lock) {
            return rooms.get(sessionToRoom.get(sessionId));
        }
    }

    // 查询某条连接属于哪个房间
    public String getRoomId(String sessionId) {
        synchronized (lock) {
            return rooms.get(sessionToRoom.get(sessionId)).getId();
        }
    }

    public Set<String> getSessionIdsInRoom(String sessionId) {
        synchronized (lock) {
            return getSessionIds(sessionToRoom.get(sessionId));
        }
    }

    public void handleChatMsg(String sessionId, RoomChatMsg msg){
        synchronized (lock) {
            // 存聊天消息
            GameRoom gameRoom = getRoom(sessionId);
            gameRoom.addChatMsg(msg);
        }
    }

    public List<RoomChatMsg> getChatMsgList(String sessionId) {
        synchronized (lock) {
            return rooms.get(sessionToRoom.get(sessionId)).getChatMsgList();
        }
    }

    public boolean isPlayerInRoom(Long userId) {
        synchronized (lock) {
            return playerIdToRoomId.containsKey(userId);
        }
    }

    public String getPlayerRoomId(Long userId) {
        synchronized (lock) {
            return playerIdToRoomId.get(userId);
        }
    }

    public Set<String> getSessionIds(String roomId) {
        synchronized (lock) {
            GameRoom room = getRoomById(roomId);

            Set<String> sessions = new HashSet<>();

            for(Long userId : room.getPlayerIds()) {
                String sessionId = playerService.getSnapshot(userId).sessionId();
                if(sessionId != null) {
                    sessions.add(sessionId);
                }
            }

            return sessions;
        }
    }

    public void removeSession(String sessionId) {
        synchronized (lock) {
            sessionToRoom.remove(sessionId);
        }
    }
}
