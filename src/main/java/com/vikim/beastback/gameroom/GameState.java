package com.vikim.beastback.gameroom;

import com.vikim.beastback.card.Card;
import com.vikim.beastback.card.CardRole;
import com.vikim.beastback.card.CardSnapshot;
import com.vikim.beastback.card.Position;
import com.vikim.beastback.common.BusinessException;
import com.vikim.beastback.common.ErrorCode;
import lombok.Getter;
import lombok.Setter;

import java.util.*;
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

    public boolean isPositionOutOfTable(Position p) {
        return p.x() < 0 || p.x() > 3 || p.y() < 0 || p.y() > 3;
    }

    // move or fight
    public GameResult moveCard(
            Long playerId,
            Position sourcePosition,
            Position targetPosition,
            Set<Long> playerIds
    ) {
        // sourcePosition 和 targetPosition 必须是棋盘上的 16 个位子
        if(isPositionOutOfTable(sourcePosition) || isPositionOutOfTable(targetPosition)) {
            throw new BusinessException(ErrorCode.POSITIONS_OUT_OF_TABLE);
        }

        // 二者不能相同
        if(sourcePosition.isSame(targetPosition)) {
            throw new BusinessException(ErrorCode.POSITIONS_CONFLICT);
        }

        Card sourceCard = getCardFromGameTableByPosition(sourcePosition);

        // 不能操作空位置
        if(sourceCard == null) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED);
        }

        CardSnapshot sourceCardSnapshot = sourceCard.snapshot();

        // 必须是已 revealed 才能操作
        if(!sourceCardSnapshot.revealed()) {
            throw new BusinessException(ErrorCode.CANNOT_MOVE_COVER);
        }

        // 校验卡片所属 playerId
        if(!Objects.equals(playerId, sourceCardSnapshot.playerId())) {
            throw new BusinessException(ErrorCode.NOT_YOUR_CARD);
        }

        // 到这里已经能保证位置在棋盘内 + 是不同的位置了

        // 如果是 虎，则 targetPosition 可以是任一（空位置 or 已 revealed 的非自己的卡片）
        // 如果不是虎，则 targetPosition 可以是 上下左右任一（空位置 or 已 revealed 的非自己的卡片）
        if(!CardRole.Tiger.equals(sourceCardSnapshot.role())) {
            // targetPosition 需要是 sourcePosition 上下左右任一位置
            if(!sourcePosition.isAdjacent(targetPosition)) {
                throw new BusinessException(ErrorCode.INVALID_TARGET_POSITION);
            }
        }

        Card targetCard = getCardFromGameTableByPosition(targetPosition);

        // 目标位置为空位置
        if(targetCard == null) {
            // move card to target
            updateGameTablePosition(targetPosition, sourceCard);

            // clear source position
            updateGameTablePosition(sourcePosition, null);

            return new GameResult(GameResultType.PENDING, null);
        }
        // 目标位置不是空位置
        else {
            CardSnapshot targetCardSnapshot = targetCard.snapshot();

            // target card 如果未翻起
            if(!targetCardSnapshot.revealed()) {
                throw new BusinessException(ErrorCode.TARGET_POSITION_IS_COVER);
            }

            // target card 已翻起
            // 不能移动到自己的、已有 card 的位置
            if(Objects.equals(playerId, targetCardSnapshot.playerId())) {
                throw new BusinessException(ErrorCode.TARGET_POSITION_NOT_EMPTY);
            }

            // fight
            int result = fight(sourceCardSnapshot, targetCardSnapshot);
            if(result == 0) {
                // 0 抵消
                updateGameTablePosition(sourcePosition, null);
                updateGameTablePosition(targetPosition, null);
                sourceCard.markKilled();
                targetCard.markKilled();
            }
            else if(result == 1) {
                // 1 胜
                updateGameTablePosition(sourcePosition, null);
                updateGameTablePosition(targetPosition, sourceCard);
                targetCard.markKilled();
            }
            else {
                // -1 败
                updateGameTablePosition(sourcePosition, null);
                sourceCard.markKilled();
            }

            // 输赢平局判定
            return checkGameResult(playerIds);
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

    public GameResult checkGameResult(Set<Long> playerIds) {
        Map<Long, Integer> playerIdToKilledNum = new HashMap<>();
        for(Long id: playerIds) {
            playerIdToKilledNum.put(id, 0);
        }

        // 检查 cards 的 killed
        for(Card card: cards) {
            if(card.isKilled()) {
                playerIdToKilledNum.put(card.getPlayerId(), playerIdToKilledNum.get(card.getPlayerId()) + 1);
            }
        }

        int totalKilledNum = 0;
        for(Long id: playerIds) {
            totalKilledNum += playerIdToKilledNum.get(id);
        }

        // 如果 killed num 为 16
        if(totalKilledNum == 16) {
            // 平局
            return new GameResult(GameResultType.SAME, null);
        }

        for(Long id: playerIds) {
            // 败者
            if(playerIdToKilledNum.get(id) == 8) {
                return new GameResult(GameResultType.SETTLED, id);
            }
        }

        // 游戏未结束
        return new GameResult(GameResultType.PENDING, null);
    }
}
