package com.vikim.beastback.gameroom;

import com.vikim.beastback.card.Position;
import com.vikim.beastback.player.PlayerService;
import com.vikim.beastback.common.BusinessException;
import com.vikim.beastback.common.ErrorCode;
import com.vikim.beastback.common.UserAuthentication;
import com.vikim.beastback.player.PlayerSnapshot;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

import java.util.*;

// 管理房间的创建、加入、离开
// 不负责 ws 消息的发送
@Component
@RequiredArgsConstructor
@Slf4j
public class GameRoomService {

    // roomId -> GameRoom
    private final Map<String, GameRoom> rooms =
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
            validateSessionId(session.getId(), getUserId(session));

            ensureNotInRoom(getUserId(session));

            GameRoom gameRoom = new GameRoom(getUserId(session));
            rooms.put(gameRoom.getId(), gameRoom);
            playerIdToRoomId.put(getUserId(session), gameRoom.getId());

            return snapshot(gameRoom);
        }
    }

    // 确保在 lock 中调用
    private void ensureNotInRoom(Long userId) {
        if (playerIdToRoomId.containsKey(userId)) {
            throw new BusinessException(ErrorCode.ALREADY_IN_ROOM);
        }
    }

    private RoomSnapshot snapshot(GameRoom gameRoom) {
        return new RoomSnapshot(gameRoom.getId(), getMembers(gameRoom.getId()), getSessionIds(gameRoom.getId()));
    }

    // 加入房间
    public RoomSnapshot join(
            WebSocketSession session,
            String roomId) {

        synchronized (lock) {
            validateSessionId(session.getId(), getUserId(session));

            ensureNotInRoom(getUserId(session));

            if (roomId == null || roomId.isBlank()) {
                throw new BusinessException(ErrorCode.INVALID_ROOM_ID);
            }

            GameRoom gameRoom = getRoomById(roomId);

            if (gameRoom.getPlayerNum() >= 2) {
                throw new BusinessException(ErrorCode.ROOM_FULL);
            }

            gameRoom.join(getUserId(session));
            playerIdToRoomId.put(getUserId(session), roomId);

            return snapshot(gameRoom);
        }
    }

    // 玩家主动离开房间
    public LeaveRoomResult leave(WebSocketSession session) {
        synchronized (lock) {
            validateSessionId(session.getId(), getUserId(session));

            if (!isPlayerInRoom(getUserId(session))) {
                throw new BusinessException(ErrorCode.NOT_IN_ROOM);
            }

            return removeMember(getUserId(session));
        }
    }

    private LeaveRoomResult removeMember(Long userId) {
        // 仅在已获得 lock 后调用

        String roomId = getPlayerRoomId(userId);
        log.info("🚪 remove 玩家 {} from 房间 {}", userId, roomId);

        GameRoom gameRoom = rooms.get(roomId);

        // 如果比赛已经开始，离开房间则比赛要终止
        boolean gameStarted = false;
        GameStateSnapshot gameStateSnapshot = gameRoom.getGameStateSnapshot();
        if(gameStateSnapshot != null && gameStateSnapshot.gameStarted()) {
            gameStarted = true;
            gameRoom.terminateGame();
        }

        gameRoom.leave(userId);
        playerIdToRoomId.remove(userId);

        Set<Long> remaining = Set.copyOf(gameRoom.getPlayerIds());

        if (remaining.isEmpty()) {
            rooms.remove(roomId);
            return new LeaveRoomResult(
                    new RoomSnapshot(gameRoom.getId(), List.of(), Set.of()),
                    gameStarted
            );
        }

        return new LeaveRoomResult(
                new RoomSnapshot(gameRoom.getId(), getMembers(gameRoom.getId()), Set.copyOf(getSessionIds(gameRoom.getId()))),
                gameStarted
        );
    }

    public RoomState togglePlayerPrepared(WebSocketSession session, boolean prepared) {
        synchronized (lock) {
            validateSessionId(session.getId(), getUserId(session));

            GameRoom room = getRoomByPlayerId(getUserId(session));
            room.togglePlayerPrepared(getUserId(session), prepared);

            RoomSnapshot roomSnapshot = snapshot(room);
            GameStateSnapshot gameStateSnapshot =  room.initGame();

            return new RoomState(
                    roomSnapshot,
                    gameStateSnapshot,
                    null
            );
        }
    }

    public RoomState revealCard(WebSocketSession session, Position position) {
        synchronized (lock) {
            validateSessionId(session.getId(), getUserId(session));

            GameRoom room = getRoomByPlayerId(getUserId(session));
            room.revealCard(getUserId(session), position);

            RoomSnapshot roomSnapshot = snapshot(room);
            GameStateSnapshot gameStateSnapshot = room.getGameStateSnapshot();

            return new RoomState(
                    roomSnapshot,
                    gameStateSnapshot,
                    null
            );
        }
    }

    public RoomState moveCard(WebSocketSession session, Position sourcePosition, Position targetPosition) {
        synchronized (lock) {
            validateSessionId(session.getId(), getUserId(session));

            GameRoom room = getRoomByPlayerId(getUserId(session));
            GameResult gameResult = room.moveCard(getUserId(session), sourcePosition, targetPosition);

            RoomSnapshot roomSnapshot = snapshot(room);
            GameStateSnapshot gameStateSnapshot = room.getGameStateSnapshot();

            return new RoomState(
                    roomSnapshot,
                    gameStateSnapshot,
                    gameResult
            );
        }
    }

    public RoomState surrender(WebSocketSession session) {
        synchronized (lock) {
            validateSessionId(session.getId(), getUserId(session));

            GameRoom room = getRoomByPlayerId(getUserId(session));
            GameResult gameResult = room.surrender(getUserId(session));

            RoomSnapshot roomSnapshot = snapshot(room);
            GameStateSnapshot gameStateSnapshot = room.getGameStateSnapshot();

            return new RoomState(
                    roomSnapshot,
                    gameStateSnapshot,
                    gameResult
            );
        }
    }

    public RoomSnapshot getRoomSnapshot(WebSocketSession session) {
        synchronized (lock) {
            validateSessionId(session.getId(), getUserId(session));

            String roomId = playerIdToRoomId.get(getUserId(session));

            // 用户之前不在房间中
            if(roomId == null) {
                return null;
            }

            GameRoom room = rooms.get(roomId);

            return snapshot(room);
        }
    }

    public RoomState getRoomState(WebSocketSession session) {
        synchronized (lock) {
            validateSessionId(session.getId(), getUserId(session));

            try {
                GameRoom room = getRoomByPlayerId(getUserId(session));

                return new RoomState(
                        snapshot(room),
                        room.getGameStateSnapshot(),
                        null
                );
            } catch (BusinessException e) {
                log.warn("getRoomState error", e);

                return null;
            }
        }
    }

    public LeaveRoomResult disconnect(Long userId) {
        synchronized (lock) {
            // 如果 player 不在房间，则 return
            if (!playerIdToRoomId.containsKey(userId)) {
                return null;
            }

            // 如果 player 此时的 sessionId 不为 null，则 return
            if(playerService.getPlayerSessionId(userId) != null) {
                return null;
            }

            return removeMember(userId);
        }
    }

    private GameRoom getRoomById(String roomId) {
        GameRoom room = rooms.get(roomId);

        if(room == null) {
            throw new BusinessException(ErrorCode.ROOM_NOT_FOUND);
        }

        return room;
    }

    public Set<String> handleChatMsg(String sessionId, Long userId, RoomChatMsg msg){
        synchronized (lock) {
            validateSessionId(sessionId, userId);

            // 存聊天消息
            GameRoom gameRoom = getRoomById(getPlayerRoomId(userId));
            gameRoom.addChatMsg(msg);

            return getSessionIds(gameRoom.getId());
        }
    }

    public boolean isPlayerInRoom(Long userId) {
        synchronized (lock) {
            return playerIdToRoomId.containsKey(userId);
        }
    }

    public String getPlayerRoomId(Long userId) {
        synchronized (lock) {
            if(!playerIdToRoomId.containsKey(userId)) {
                throw new BusinessException(ErrorCode.NOT_IN_ROOM);
            }

            return playerIdToRoomId.get(userId);
        }
    }

    public GameRoom getRoomByPlayerId(Long userId) {
        synchronized (lock) {
            String roomId = getPlayerRoomId(userId);

            return getRoomById(roomId);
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

    public List<RoomMember> getMembers(String roomId) {
        synchronized (lock) {
            GameRoom room = getRoomById(roomId);

            List<RoomMember> players = new ArrayList<>();

            for(Long userId : room.getPlayerIds()) {
                PlayerSnapshot playerSnapshot = playerService.getSnapshot(userId);
                if(playerSnapshot != null) {
                    RoomMember roomMember = new RoomMember(
                            playerSnapshot.id(),
                            playerSnapshot.online(),
                            playerSnapshot.onlineVersion(),
                            room.getPlayerPrepared(playerSnapshot.id())
                    );

                    players.add(roomMember);
                }
            }

            return players;
        }
    }

    public void validateSessionId(String sessionId, Long userId){
        // 检查 session ?= player 当前的 sessionId
        if(!Objects.equals(sessionId, playerService.getPlayerSessionId(userId))) {
            throw new BusinessException(ErrorCode.INVALID_SESSION);
        }
    }
}
