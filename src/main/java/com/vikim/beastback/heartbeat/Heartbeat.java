package com.vikim.beastback.heartbeat;

import java.util.concurrent.ScheduledFuture;

public class Heartbeat {
    private ScheduledFuture<?> pingFuture;

    private ScheduledFuture<?> timeoutFuture;

    public Heartbeat(){}

    public synchronized void setPingFuture(ScheduledFuture<?> pingFuture) {
        this.pingFuture = pingFuture;
    }

    public synchronized void setTimeoutFuture(ScheduledFuture<?> timeoutFuture) {
        this.timeoutFuture = timeoutFuture;
    }

    public synchronized void clearTimeoutFuture() {
        // 清除 5s 响应超时定时器
        if(timeoutFuture != null) {
            timeoutFuture.cancel(false);
            timeoutFuture = null;
        }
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
        clearTimeoutFuture();
    }
}
