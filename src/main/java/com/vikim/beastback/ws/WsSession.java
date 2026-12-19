package com.vikim.beastback.ws;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// ws 连接管理
@Component
@RequiredArgsConstructor
public class WsSession {

    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();

    // 不同连接的建立和关闭回调 可能在不同线程执行，共享的 HashSet 没有同步保护，所以不能用 HashSet
    private final Set<String> rejectedSessionIds = ConcurrentHashMap.newKeySet();

    private final ObjectMapper objectMapper;

    public int size(){
        return sessions.size();
    }

    public void add(WebSocketSession session){
        // 包装 Session，协调对同一 ws 连接的并发发送
        WebSocketSession safeSession =
                new ConcurrentWebSocketSessionDecorator(
                        session,
                        10_000,      // 发送时间限制：10秒
                        64 * 1024    // 缓冲区限制：64KB
                );

        sessions.put(safeSession.getId(), safeSession);
    }

    public void remove(String sessionId) {
        sessions.remove(sessionId);
    }

    public void send(WebSocketSession session, WsResponse response) throws IOException {
        WebSocketSession target =
                sessions.get(session.getId());

        if (target == null || !target.isOpen()) {
            return;
        }

        String json =
                objectMapper.writeValueAsString(response);

        target.sendMessage(new TextMessage(json));
    }

    public void sendToSessionId(String sessionId, WsResponse response) throws IOException {
        WebSocketSession target =
                sessions.get(sessionId);

        if (target == null || !target.isOpen()) {
            return;
        }

        String json =
                objectMapper.writeValueAsString(response);

        target.sendMessage(new TextMessage(json));
    }

    public void broadcast(WsResponse response) throws IOException {
        for (WebSocketSession session : sessions.values()) {
            send(session, response);
        };
    }

    public void sendPingToSessionId(String sessionId, String roundId) throws IOException {
        WebSocketSession target =
                sessions.get(sessionId);

        if (target == null || !target.isOpen()) {
            return;
        }

        UUID uuid = UUID.fromString(roundId);

        // UUID 是 128 位，刚好 16 字节
        ByteBuffer payload = ByteBuffer.allocate(16);
        payload.putLong(uuid.getMostSignificantBits());  // 高 64 位
        payload.putLong(uuid.getLeastSignificantBits()); // 低 64 位
        payload.flip(); // 切换到读模式

        PingMessage ping = new PingMessage(payload);

        target.sendMessage(ping);
    }

    public void closeSession(String sessionId) throws IOException {
        WebSocketSession target =
                sessions.get(sessionId);

        if (target == null || !target.isOpen()) {
            return;
        }

        target.close(CloseStatus.SESSION_NOT_RELIABLE);
    }

    public void preventSessionFromEstablishing(String sessionId) throws IOException {
        WebSocketSession target =
                sessions.get(sessionId);

        if (target == null || !target.isOpen()) {
            return;
        }

        rejectedSessionIds.add(sessionId);

        CloseStatus closeStatus = new CloseStatus(4009, "ACCOUNT_ALREADY_ONLINE");

        target.close(closeStatus);
    }

    public boolean isRejectedSessionId(String sessionId) {
        return rejectedSessionIds.remove(sessionId);
    }

    public void logSessionOut(String sessionId) throws IOException {
        WebSocketSession target =
                sessions.get(sessionId);

        if (target == null || !target.isOpen()) {
            return;
        }

        CloseStatus closeStatus = new CloseStatus(4001, "logout");

        target.close(closeStatus);
    }

    public boolean isSessionOpen(String sessionId) {
        if(sessions.get(sessionId) == null) return false;

        return sessions.get(sessionId).isOpen();
    }
}
