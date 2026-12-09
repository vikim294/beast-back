package com.vikim.beastback.heartbeat;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;

public class Heartbeat {
    private ScheduledFuture<?> pingFuture;

    private ScheduledFuture<?> timeoutFuture;

    private int timeoutCount;

    private String roundId;

    public Heartbeat(){}

    public synchronized void setPingFuture(ScheduledFuture<?> pingFuture) {
        this.pingFuture = pingFuture;
    }

    public synchronized void setTimeoutFuture(ScheduledFuture<?> timeoutFuture) {
        this.timeoutFuture = timeoutFuture;
    }

    public synchronized void clearTimeoutFuture(String roundId) {
        // 检查 roundId
        if(!Objects.equals(roundId, this.roundId)) return;

        // 清除 5s 响应超时定时器
        if(timeoutFuture != null) {
            timeoutFuture.cancel(false);
            timeoutFuture = null;
        }

        timeoutCount = 0;
    }

    public synchronized void clearAll() {
        if(pingFuture == null && timeoutFuture == null) {
            return;
        }

        // 移除心跳定时器
        if(pingFuture != null) {
            pingFuture.cancel(false);
            pingFuture = null;
        }

        // 清除 5s 响应超时定时器
        if(timeoutFuture != null) {
            timeoutFuture.cancel(false);
            timeoutFuture = null;
        }

        timeoutCount = 0;
    }

    public synchronized String setRoundId() {
        roundId = UUID.randomUUID().toString();
        return roundId;
    }

    public synchronized boolean handlePongTimeout(String roundId) {
        // 阻止旧轮次的 handlePongTimeout 修改新轮次的状态
        if(!Objects.equals(roundId, this.roundId)) {
            return false;
        }

        // 检查此时是否已经收到了 pong
        if(timeoutFuture == null && timeoutCount == 0) {
            return false;
        }

        timeoutFuture = null;

        if(timeoutCount >= 3) return false;

        timeoutCount++;

        return timeoutCount == 3;
    }
}
