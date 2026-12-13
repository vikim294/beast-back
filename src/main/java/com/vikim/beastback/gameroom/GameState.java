package com.vikim.beastback.gameroom;

public class GameState {
    // 游戏是否已开始
    private boolean gameStarted;

    // 游戏状态版本号
    private int version;

    // 当前行动的 playerId
    private Long currentPlayerId;

    public GameState(Long playerId){
        gameStarted = true;
        version = 1;
        currentPlayerId = playerId;
    }

    public GameStateSnapshot snapshot() {
        return new GameStateSnapshot(
                gameStarted,
                version,
                currentPlayerId
        );
    }
}
