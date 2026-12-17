package com.vikim.beastback.gameroom;
import com.vikim.beastback.card.Position;
import com.vikim.beastback.common.BusinessException;
import com.vikim.beastback.common.ErrorCode;
import lombok.Getter;

import java.security.SecureRandom;
import java.util.*;

public class GameRoom {
    // room id
    @Getter
    private final String id;

    // userId 列表
    private final Set<Long> playerIds = new HashSet<>();

    private final Map<Long, Boolean> playerIdToPrepared = new HashMap<>();

    private GameState gameState;

    // chat msg requestId -> RoomChatMsg
    // todo 如果重连时不需要回显房间消息的话，服务端没必要保存吧？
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

    public void togglePlayerPrepared(Long playerId, boolean prepared) {
        if(!playerIds.contains(playerId)) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        playerIdToPrepared.put(playerId, prepared);
    }

    public boolean getPlayerPrepared(Long playerId) {
        if(!playerIds.contains(playerId)) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        Boolean prepared = playerIdToPrepared.get(playerId);
        if(prepared == null) return false;

        return prepared;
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

    public boolean isAllPrepared(){
        // 房间人数 = 2
        if(playerIds.size() != 2) {
            return false;
        }

        // 检查 2 人是否准备
        for (Long id : playerIds) {
            if (!Boolean.TRUE.equals(playerIdToPrepared.get(id))) {
                return false; // 只要发现一个没准备（或状态缺失），直接返回 false
            }
        }

        return true;
    }

    public GameStateSnapshot initGame() {
        if(!isAllPrepared()) {
            return null;
        }

        // todo 暂时先指定第一个 player 为先手
        List<Long> playerIdList = playerIds.stream().toList();
        Long currentPlayerId = playerIdList.getFirst();

        gameState = new GameState(currentPlayerId);
        gameState.initTable(getPlayerIds());

        return gameState.snapshot();
    }

    public GameStateSnapshot getGameStateSnapshot() {
        if(gameState == null) return null;

        return gameState.snapshot();
    }

    public void terminateGame() {
        playerIdToPrepared.clear();
        gameState = null;
    }

    private void computeNextPlayer() {
        Long newCurrentPlayerId = null;

        for(Long id: playerIds) {
            if(!Objects.equals(gameState.getCurrentPlayerId(), id)) {
                newCurrentPlayerId = id;
            }
        }

        gameState.setCurrentPlayerId(newCurrentPlayerId);
    }

    public void revealCard(Long playerId, Position position) {
        if(gameState == null) {
            throw new RuntimeException("gameState is null");
        }

        // 校验当前行动的 playerId
        Long currentPlayerId = gameState.getCurrentPlayerId();
        if(!Objects.equals(playerId, currentPlayerId)) {
            throw new BusinessException(ErrorCode.NOT_YOUR_TURN);
        }

        gameState.revealCard(position);

        computeNextPlayer();

        gameState.setVersion(gameState.getVersion() + 1);
    }

    public GameResult moveCard(Long playerId, Position sourcePosition, Position targetPosition) {
        if(gameState == null) {
            throw new RuntimeException("gameState is null");
        }

        // 校验当前行动的 playerId
        Long currentPlayerId = gameState.getCurrentPlayerId();
        if(!Objects.equals(playerId, currentPlayerId)) {
            throw new BusinessException(ErrorCode.NOT_YOUR_TURN);
        }

        GameResult gameResult = gameState.moveCard(playerId, sourcePosition, targetPosition, playerIds);

        switch (gameResult.type()) {
            case PENDING -> {
                computeNextPlayer();
                gameState.setVersion(gameState.getVersion() + 1);
            }

            case SAME, SETTLED -> {
                terminateGame();
            }
        }

        return gameResult;
    }

    public GameResult surrender(Long playerId){
        if(gameState == null) {
            throw new RuntimeException("gameState is null");
        }

        // 校验当前行动的 playerId
        Long currentPlayerId = gameState.getCurrentPlayerId();
        if(!Objects.equals(playerId, currentPlayerId)) {
            throw new BusinessException(ErrorCode.NOT_YOUR_TURN);
        }

        terminateGame();

        return new GameResult(
                GameResultType.SETTLED,
                playerId
        );
    }

}
