package com.vikim.beastback.player;

import com.vikim.beastback.user.Gender;
import lombok.Getter;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;

public class Player {

    @Getter
    private final Long id;

    private String username;
    private Gender gender;
    private String sessionId;

    private boolean online;

    private int onlineVersion;

    private ScheduledFuture<?> offlineFuture;

    // 注册宽限期定时器时，设置 id
    // 宽限期到期执行回调时，注册时的 id 比如等于当前 id 才允许执行回调
    private String offlineFutureId;

    public Player(Long id, String sessionId, String username, Gender gender) {
        this.id = id;
        this.sessionId = sessionId;
        this.username = username;
        this.gender = gender;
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

        offlineFutureId = null;
    }

    public synchronized String getSessionId() {
        return sessionId;
    }

    public synchronized ScheduledFuture<?> getOfflineFuture() {
        return offlineFuture;
    }

    public synchronized boolean setOfflineFuture(ScheduledFuture<?> offlineFuture, String id) {
        if(offlineFuture != null) {
            // 开启时
            offlineFutureId = id;
        }
        else {
            // 置为 null 时
            if(!Objects.equals(id, offlineFutureId)) {
                return false;
            }
        }

        this.offlineFuture = offlineFuture;

        return true;
    }

    public synchronized PlayerSnapshot reconnect(String sessionId, String username, Gender gender){
        PlayerSnapshot previous = getSnapshot();

        // 当前是离线才重连 更新状态
        if(!previous.online()) {
            online = true;
            clearOfflineFuture();
            this.sessionId = sessionId;
            this.username = username;
            this.gender = gender;
            this.onlineVersion++;
        }

        return previous;
    }

    public synchronized PlayerSnapshot getSnapshot() {
        return new PlayerSnapshot(
                id,
                sessionId,
                online,
                onlineVersion,
                username,
                gender
        );
    }

    public synchronized Integer markOffline(String sessionId){
        // 检查 sessionId
        if(!sessionId.equals(this.sessionId)) {
            return null;
        }

        // 如果已经离线了，则 return null
        if(!online) {
            return null;
        }

        // 更新 online 和 sessionId
        online = false;
        this.sessionId = null;
        onlineVersion++;

        return onlineVersion;
    }
}
