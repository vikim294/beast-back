package com.vikim.beastback;

import com.vikim.beastback.gameroom.RoomCommandHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.Map;

// 管理 websocket 连接的生命周期
@Component
@Slf4j
@RequiredArgsConstructor
public class GameWebSocketHandler extends TextWebSocketHandler {

    private final WsSession wsSession;
    private final GameMessageRouter messageRouter;
    private final RoomCommandHandler roomCommandHandler;

    @Override
    public void afterConnectionEstablished(
            WebSocketSession session) throws Exception {

        System.out.println("玩家连接：" + session.getId());

        // 保存 ws 连接/会话
        wsSession.add(session);

        wsSession.send(session, new WsResponse(
                "CONNECTED",
                null,
                Map.of(
                    "sessionId", session.getId()
                )
        ));

        System.out.println("当前在线连接数：" + wsSession.size());
    }

    // 客户端发送一条文本消息后，Spring 会调用这个方法处理
    @Override
    protected void handleTextMessage(
            WebSocketSession session,
            TextMessage message) throws Exception {

        // 它返回消息文本。
        // 如果客户端发送 JSON，那么得到的也是一个 JSON 字符串
        System.out.println("收到消息：" + message.getPayload());

        messageRouter.route(session, message.getPayload());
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
        log.info("玩家断开：{},{},{}", session.getId(), status.getCode(), status.getReason());

        wsSession.remove(session.getId());
        roomCommandHandler.onDisconnected(session.getId());

        System.out.println("当前在线连接数：" + wsSession.size());
    }

    @Override
    public void handleTransportError(
            WebSocketSession session,
            Throwable exception) throws Exception {
        // 发生底层通信异常时调用。
        // 例如网络发送异常、底层传输故障等。
        // 它不能代替上面的断开回调；这两个方法关注的事情不同，也不要假设每次断线都一定先经过错误回调。

        System.out.println(
                "通信错误：" + exception.getMessage()
        );

        wsSession.remove(session.getId());
        roomCommandHandler.onDisconnected(session.getId());

        if (session.isOpen()) {
            session.close(CloseStatus.SERVER_ERROR);
        }
    }
}
