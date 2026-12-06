package com.vikim.beastback.gameroom;
import com.vikim.beastback.common.BusinessException;
import com.vikim.beastback.common.ErrorCode;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.security.SecureRandom;
import java.util.*;

@Slf4j
public class GameRoom {
    // room id
    @Getter
    private final String id;

    // userId 列表
    private final Set<Long> playerIds = new HashSet<>();

    // chat msg requestId -> RoomChatMsg
    private final LinkedHashMap<String, RoomChatMsg> chatMsgList = new LinkedHashMap<>();

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    public GameRoom(
            Long hostId
    ){
        id = generateRoomNum();
        playerIds.add(hostId);
    }

    private String generateRoomNum() {
        // todo 唯一性校验和重试逻辑
        int code = SECURE_RANDOM.nextInt(10_000);
        return String.format("%04d", code);
    }

    public void join(
            Long playerId
    ){
        playerIds.add(playerId);
    }

    public void leave(
            Long playerId
    ){
        playerIds.remove(playerId);
    }

    public int getPlayerNum() {
        return playerIds.size();
    }

    public Set<Long> getPlayerIds(){
        return Set.copyOf(playerIds);
    }

    public List<RoomChatMsg> getChatMsgList() {
        return List.copyOf(chatMsgList.values());
    }

    public void addChatMsg(RoomChatMsg msg) {
        // 校验是否存在
        if(chatMsgList.containsKey(msg.id())) {
            throw new BusinessException(ErrorCode.DUPLICATE_ROOM_CHAT_MSG);
        }

        // 保存 msg
        chatMsgList.put(msg.id(), msg);

        // 防止记录无限增长
        if (chatMsgList.size() > 100) {
            Iterator<String> iterator = chatMsgList.keySet().iterator();

            iterator.next();
            iterator.remove();
        }
    }

}
