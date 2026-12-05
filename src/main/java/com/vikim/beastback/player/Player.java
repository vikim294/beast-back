package com.vikim.beastback.player;

import lombok.Getter;

import java.util.concurrent.ScheduledFuture;

public class Player {

    @Getter
    private final Long id;

    private String sessionId;

    private boolean online;

    private ScheduledFuture<?> offlineFuture;

    public Player(Long id, String sessionId) {
        this.id = id;
        this.sessionId = sessionId;
        this.online = true;
    }

    public synchronized void clearOfflineFuture() {
        if (offlineFuture != null) {
            // 清除宽限期定时器
            // ⚠️ cancel(false) 不保证已经开始运行的定时任务会停止
            // 因此：cancel 定时器只是优化，不能作为防止旧任务误操作新连接的唯一保障
            offlineFuture.cancel(false);
            offlineFuture = null;
        }
    }

    public synchronized boolean isOnline() {
        return online;
    }

    public synchronized String getSessionId() {
        return sessionId;
    }

    public synchronized ScheduledFuture<?> getOfflineFuture() {
        return offlineFuture;
    }

    public synchronized void setOfflineFuture(ScheduledFuture<?> offlineFuture) {
        this.offlineFuture = offlineFuture;
    }

    public synchronized boolean reconnect(String sessionId){
        boolean previousOnline = online;

        online = true;
        clearOfflineFuture();
        this.sessionId = sessionId;

        return previousOnline;
    }

    public synchronized PlayerSnapshot getSnapshot() {
        return new PlayerSnapshot(
                id,
                sessionId,
                online
        );
    }

    public synchronized boolean markOffline(String sessionId){
        // 检查 sessionId
        if(!sessionId.equals(this.sessionId)) {
            return false;
        }

        // 如果已经离线了，则 return false
        if(!online) {
            return false;
        }

        // 更新 online 和 sessionId
        online = false;
        this.sessionId = null;

        return true;
    }
}
