package com.g2rain.common.exception.protocol;

import com.fasterxml.jackson.annotation.JsonValue;
import com.g2rain.common.exception.ErrorKind;

/**
 * OpenAI 错误体的 {@code type} 取值。
 *
 * @author alpha
 * @since 2026/12/7
 */
public enum OpenAiErrorType {

    /**
     * 请求不合法。
     */
    INVALID_REQUEST("invalid_request_error"),

    /**
     * 凭证无效。
     */
    AUTHENTICATION("authentication_error"),

    /**
     * 已登录但无权执行。
     */
    PERMISSION("permission_error"),

    /**
     * 目标不存在。
     */
    NOT_FOUND("not_found_error"),

    /**
     * 额度用尽。
     */
    INSUFFICIENT_QUOTA("insufficient_quota"),

    /**
     * 频率超限。
     */
    RATE_LIMIT("rate_limit_error"),

    /**
     * 服务端错误。
     */
    SERVER("server_error");

    @JsonValue
    private final String value;

    OpenAiErrorType(String value) {
        this.value = value;
    }

    /**
     * 协议字符串。
     *
     * @return OpenAI {@code type} 取值
     */
    public String value() {
        return value;
    }

    /**
     * 由语义类别得到协议 {@code type}。
     *
     * @param kind 语义类别
     * @return 协议类型
     */
    public static OpenAiErrorType of(ErrorKind kind) {
        return switch (kind) {
            case INVALID_ARGUMENT, CONFLICT, PAYLOAD_TOO_LARGE, FAILED_PRECONDITION, CANCELLED -> INVALID_REQUEST;
            case UNAUTHENTICATED -> AUTHENTICATION;
            case PERMISSION_DENIED -> PERMISSION;
            case NOT_FOUND -> NOT_FOUND;
            case QUOTA_EXCEEDED -> INSUFFICIENT_QUOTA;
            case RATE_LIMITED -> RATE_LIMIT;
            case INTERNAL, UNIMPLEMENTED, UPSTREAM_FAILED, UNAVAILABLE, TIMEOUT -> SERVER;
        };
    }
}
