package com.vikim.beastback.gameroom;

import com.vikim.beastback.card.Card;
import com.vikim.beastback.card.CardRole;
import com.vikim.beastback.card.CardSnapshot;
import com.vikim.beastback.card.Position;
import com.vikim.beastback.common.BusinessException;
import com.vikim.beastback.common.ErrorCode;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public class GameState {
    // 游戏是否已开始
    private boolean gameStarted;

    // 游戏状态版本号
    @Getter
    @Setter
    private int version;

    // 当前行动的 playerId
    @Getter
    @Setter
    private Long currentPlayerId;

    static final List<CardRole> CARD_ROLE_LIST = List.of(
            CardRole.Elephant,
            CardRole.Lion,
            CardRole.Tiger,
            CardRole.Leopard,
            CardRole.Wolf,
            CardRole.Dog,
            CardRole.Cat,
            CardRole.Rat
    );

    // 16 张卡片
    private final List<Card> cards = new ArrayList<>();

    // 二维数组
    private Card[][] gameTable;

    // 16 个位置
    static final List<Position> POSITION_LIST = List.of(
            new Position(0, 0), new Position(0, 1), new Position(0, 2), new Position(0, 3),
            new Position(1, 0), new Position(1, 1), new Position(1, 2), new Position(1, 3),
            new Position(2, 0), new Position(2, 1), new Position(2, 2), new Position(2, 3),
            new Position(3, 0), new Position(3, 1), new Position(3, 2), new Position(3, 3)
    );

    public GameState(Long playerId){
        gameStarted = true;
        version = 1;
        currentPlayerId = playerId;
    }

    public GameStateSnapshot snapshot() {
        // 未 revealed card 为 cover
        // 已 revealed + killed 的为 null
        // 已 revealed 的可见

        CardSnapshot[][] gt = new CardSnapshot[4][4];

        if(gameTable != null) {
            for(int i = 0; i < gameTable.length; i++) {
                for(int j = 0; j < gameTable[i].length; j++) {
                    Card card = gameTable[i][j];

                    // 空位置
                    if(card == null) {
                        gt[i][j] = null;
                    }
                    // 未 revealed
                    else if(!card.isRevealed()) {
                        gt[i][j] = card.getCover();
                    }
                    else if(card.isKilled()) {
                        gt[i][j] = null;
                    }
                    // 已 revealed + 未 killed
                    else {
                        gt[i][j] = card.snapshot();
                    }
                }
            }
        }

        return new GameStateSnapshot(
                gameStarted,
                version,
                currentPlayerId,
                gt
        );
    }

    private <T> T popRandomElement(List<T> someList) {
        // 如果列表为空
        if (someList == null || someList.isEmpty()) {
            throw new RuntimeException("list is null or empty");
        }

        // nextInt(bound) 生成 [0, bound) 的随机数，即 [0, size - 1]
        int randomIndex = ThreadLocalRandom.current().nextInt(someList.size());
        T item = someList.get(randomIndex);

        if(randomIndex != someList.size() - 1) {
            someList.set(randomIndex, someList.getLast());
        }
        someList.removeLast();

        return item;
    }

    // 初始化 16 张 cards 并放入 table
    public void initTable(Set<Long> playerIds){
        gameTable = new Card[4][4];

        List<Position> positionList = new ArrayList<>(POSITION_LIST);

        for(Long playerId: playerIds) {
            // 对每个 player
            for(CardRole role: CARD_ROLE_LIST) {
                Card card = new Card(role, playerId);

                // 随机从 [0, positionList.size - 1] 取一个位置
                Position position = popRandomElement(positionList);

                // card 存入 cards
                cards.add(card);

                // card 放入 table
                updateGameTablePosition(position, card);
            }
        }
    }

    public Card getCardFromGameTableByPosition(Position position) {
        return gameTable[position.x()][position.y()];
    }

    public void updateGameTablePosition(Position position, Card card) {
        gameTable[position.x()][position.y()] = card;
    }

    public void revealCard(
            Position position
    ) {
        Card card = getCardFromGameTableByPosition(position);

        // 校验操作位置
        if(card == null) {
            throw new BusinessException(ErrorCode.NO_CARD_HERE);
        }

        card.reveal();
    }

    // todo 移动规则（棋盘内、上下左右、虎可飞）
    public void moveCard(
            Long playerId,
            Position sourcePosition,
            Position targetPosition
    ) {
        // move or fight
        Card sourceCard = getCardFromGameTableByPosition(sourcePosition);

        // 不能操作空位置
        if(sourceCard == null) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED);
        }

        CardSnapshot sourceCardSnapshot = sourceCard.snapshot();

        // 校验 playerId
        if(Objects.equals(playerId, sourceCardSnapshot.playerId())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED);
        }

        Card targetCard = getCardFromGameTableByPosition(targetPosition);

        if(targetCard == null) {
            // move to target

            updateGameTablePosition(targetPosition, sourceCard);

            // clear source position
            updateGameTablePosition(sourcePosition, null);
        }
        else {
            CardSnapshot targetCardSnapshot = targetCard.snapshot();

            // target card 如果未翻起
            if(!targetCardSnapshot.revealed()) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED);
            }

            // target card 已翻起
            // 不能移动到自己的、已有 card 的位置
            if(Objects.equals(playerId, targetCardSnapshot.playerId())) {
                throw new BusinessException(ErrorCode.VALIDATION_FAILED);
            }

            // fight
            int result = fight(sourceCardSnapshot, targetCardSnapshot);
            if(result == 0) {
                // 0 抵消
                updateGameTablePosition(sourcePosition, null);
                updateGameTablePosition(targetPosition, null);
            }
            else if(result < 0) {
                // 1 胜
                updateGameTablePosition(sourcePosition, null);
                updateGameTablePosition(targetPosition, sourceCard);
            }
            else {
                // -1 败
                updateGameTablePosition(sourcePosition, null);
            }
        }
    }

    public int fight(CardSnapshot sourceCardSnapshot, CardSnapshot targetCardSnapshot) {
        // 0 抵消 1 胜 -1 败

        // 象 -> 鼠
        if(CardRole.Elephant.equals(sourceCardSnapshot.role()) && CardRole.Rat.equals(targetCardSnapshot.role())) {
            return -1;
        }

        // 鼠 -> 象
        if(CardRole.Rat.equals(sourceCardSnapshot.role()) && CardRole.Elephant.equals(targetCardSnapshot.role())) {
            return 1;
        }

        // 普遍规则
        int result = sourceCardSnapshot.role().getCode() - targetCardSnapshot.role().getCode();

        if(result == 0) {
            return 0;
        }
        else if(result < 0) {
            return 1;
        }
        else return -1;
    }
}
