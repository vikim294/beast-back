package com.vikim.beastback.common;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/*
    集中管理业务码、HTTP 状态码、响应消息
 */
@Getter
public enum ErrorCode {
    VALIDATION_FAILED(
            40000,
            HttpStatus.BAD_REQUEST,
            "请求参数校验失败"
    ),

    INVALID_VERIFICATION_CODE(
            40001,
            HttpStatus.BAD_REQUEST,
            "验证码无效"
    ),

    USER_NOT_FOUND(
            40004,
            HttpStatus.NOT_FOUND,
            "用户不存在"
    ),

    AUTHENTICATION_REQUIRED(
            40001,
            HttpStatus.UNAUTHORIZED,
            "未登录或访问令牌无效"
    ),

    ACCESS_DENIED(
            40003,
            HttpStatus.FORBIDDEN,
            "无权访问该资源"
    ),

    INVALID_SESSION(
            41000,
            HttpStatus.BAD_REQUEST,
            "session 无效"
    ),

    INVALID_ROOM_ID(
            41001,
            HttpStatus.BAD_REQUEST,
            "房间 ID 无效"
    ),

    ROOM_NOT_FOUND(
            41002,
            HttpStatus.NOT_FOUND,
            "房间不存在"
    ),

    ROOM_FULL(
            41003,
            HttpStatus.CONFLICT,
            "房间已满"
    ),

    ALREADY_IN_ROOM(
            41004,
            HttpStatus.CONFLICT,
            "已在房间中"
    ),

    NOT_IN_ROOM(
            41005,
            HttpStatus.CONFLICT,
            "当前不在房间中"
    ),

    ROOM_MEMBERS_NOT_ENOUGH(
            41006,
            HttpStatus.CONFLICT,
            "房间人数不足"
    ),

    ROOM_MEMBERS_NOT_ALL_PREPARED(
            41007,
            HttpStatus.CONFLICT,
            "房间存在未准备成员"
    ),

    DUPLICATE_ROOM_CHAT_MSG(
            42001,
            HttpStatus.CONFLICT,
            "聊天消息重复"
    ),

    INVALID_ROOM_CHAT_MSG(
            42002,
            HttpStatus.BAD_REQUEST,
            "聊天消息格式错误"
    ),

    ROOM_CHAT_MSG_TOO_LONG(
            42003,
            HttpStatus.CONTENT_TOO_LARGE,
            "聊天消息过长"
    ),

    ALREADY_SCHEDULED_HEARTBEAT(
            43001,
            HttpStatus.CONFLICT,
            "已安排心跳"
    ),

//    SEND_PING_FAILED(
//            43002,
//            HttpStatus.INTERNAL_SERVER_ERROR,
//            "服务端发送 PING 失败"
//    ),

//    CLOSE_SESSION_FAILED(
//            43003,
//            HttpStatus.INTERNAL_SERVER_ERROR,
//            "关闭 ws 会话失败"
//    ),

    INVALID_PLAYER_ID(
            44001,
            HttpStatus.BAD_REQUEST,
            "player ID 无效"
    ),

    PLAYER_NOT_EXIST(
            44002,
            HttpStatus.NOT_FOUND,
            "player 不存在"
    ),

    NOT_YOUR_TURN(
            45001,
            HttpStatus.CONFLICT,
            "不是你的回合"
    ),

    NO_CARD_HERE(
            45002,
            HttpStatus.CONFLICT,
            "该位置没有卡片"
    ),

    NOT_YOUR_CARD(
            45003,
            HttpStatus.CONFLICT,
            "不是你的卡片"
    ),

    CANNOT_MOVE_COVER(
            45004,
            HttpStatus.CONFLICT,
            "不能移动未翻开的卡片"
    ),

    POSITIONS_CONFLICT(
            45005,
            HttpStatus.CONFLICT,
            "操作位置和目标位置不能相同"
    ),

    POSITIONS_OUT_OF_TABLE(
            45006,
            HttpStatus.CONFLICT,
            "操作位置或目标位置超出棋盘"
    ),

    INVALID_TARGET_POSITION(
            45007,
            HttpStatus.CONFLICT,
            "目标位置非法"
    ),

    TARGET_POSITION_NOT_EMPTY(
            45008,
            HttpStatus.CONFLICT,
            "目标位置已有卡片"
    ),

    SOURCE_POSITION_IS_NULL(
            45009,
            HttpStatus.CONFLICT,
            "源位置为 null"
    ),

    TARGET_POSITION_IS_COVER(
            45010,
            HttpStatus.CONFLICT,
            "目标位置是 cover"
    ),

    INVALID_POSITION(
            45011,
            HttpStatus.BAD_REQUEST,
            "位置非法"
    ),

    INVALID_POSITION_DATA(
            45012,
            HttpStatus.BAD_REQUEST,
            "位置格式错误"
    ),

    INVALID_REQUEST_DATA(
            45013,
            HttpStatus.BAD_REQUEST,
            "data 必须是对象"
    ),

    INTERNAL_ERROR(
            50000,
            HttpStatus.INTERNAL_SERVER_ERROR,
            "服务器内部错误"
    ),

    LOGOUT_ERROR(
            50001,
            HttpStatus.INTERNAL_SERVER_ERROR,
            "退出登录失败"
    ),
    ;

    private final int code;
    private final HttpStatus httpStatus;
    private final String message;

    ErrorCode(int code, HttpStatus httpStatus, String message) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.message = message;
    }
}
