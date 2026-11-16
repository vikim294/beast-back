package com.vikim.beastback;

import com.vikim.beastback.gameroom.LeaveResult;
import com.vikim.beastback.gameroom.RoomException;
import com.vikim.beastback.gameroom.RoomSnapshot;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.*;

// 管理房间的创建、加入、离开
// 不负责 ws 消息的发送
@Component
@RequiredArgsConstructor
public class GameRoomService {

    // roomId -> sessionId set
    private final Map<String, Set<String>> rooms =
            new HashMap<>();

    // sessionId -> roomId
    private final Map<String, String> sessionToRoom =
            new HashMap<>();

    // 统一保护上面两个 Map
    private final Object lock = new Object();

    // 创建房间
    public RoomSnapshot create(String sessionId) {
        synchronized (lock) {
            ensureNotInRoom(sessionId);

            String roomId = UUID.randomUUID().toString();

            Set<String> members = new LinkedHashSet<>();
            members.add(sessionId);

            rooms.put(roomId, members);
            sessionToRoom.put(sessionId, roomId);

            return snapshot(roomId, members);
        }
    }

    private void ensureNotInRoom(String sessionId) {
        if (sessionToRoom.containsKey(sessionId)) {
            throw new RoomException("ALREADY_IN_ROOM");
        }
    }

    private RoomSnapshot snapshot(
            String roomId,
            Set<String> members) {

        return new RoomSnapshot(
                roomId,
                List.copyOf(members)
        );
    }

    // 加入房间
    public RoomSnapshot join(
            String sessionId,
            String roomId) {

        synchronized (lock) {
            ensureNotInRoom(sessionId);

            if (roomId == null || roomId.isBlank()) {
                throw new RoomException("INVALID_ROOM_ID");
            }

            Set<String> members = rooms.get(roomId);

            if (members == null) {
                throw new RoomException("ROOM_NOT_FOUND");
            }

            if (members.size() >= 2) {
                throw new RoomException("ROOM_FULL");
            }

            members.add(sessionId);
            sessionToRoom.put(sessionId, roomId);

            return snapshot(roomId, members);
        }
    }

    // 玩家主动离开房间
    public LeaveResult leave(String sessionId) {
        synchronized (lock) {
            if (!sessionToRoom.containsKey(sessionId)) {
                throw new RoomException("NOT_IN_ROOM");
            }

            return removeMember(sessionId);
        }
    }

    private LeaveResult removeMember(String sessionId) {
        // 仅在已获得 lock 后调用

        String roomId = sessionToRoom.remove(sessionId);
        Set<String> members = rooms.get(roomId);

        members.remove(sessionId);

        List<String> remaining = List.copyOf(members);

        if (members.isEmpty()) {
            rooms.remove(roomId);
        }

        return new LeaveResult(roomId, remaining);
    }

    // 断线时被动清理
    public LeaveResult disconnect(String sessionId) {
        synchronized (lock) {
            if (!sessionToRoom.containsKey(sessionId)) {
                return null;
            }

            return removeMember(sessionId);
        }
    }

    // 查询某条连接属于哪个房间
    public String getRoomId(String sessionId) {
        synchronized (lock) {
            return sessionToRoom.get(sessionId);
        }
    }
}
