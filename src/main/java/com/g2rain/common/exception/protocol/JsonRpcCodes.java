package com.g2rain.common.exception.protocol;

import com.g2rain.common.exception.ErrorKind;

/**
 * 语义类别与 JSON-RPC 错误码的互查。
 *
 * <p>自定义码在 {@code -32000}～{@code -32099} 区间，避开 {@code -32000}、{@code -32001}、{@code -32002}。
 * 这套自定义码只对 g2rain 自己的服务端生效。</p>
 *
 * @author alpha
 * @since 2026/12/7
 */
public final class JsonRpcCodes {

    /**
     * 错误 {@code data} 中携带 g2rain 错误码的键。
     */
    public static final String DATA_ERROR_CODE = "errorCode";

    /**
     * 标准码：解析错误。
     */
    public static final int PARSE_ERROR = -32700;

    /**
     * 标准码：请求无效。
     */
    public static final int INVALID_REQUEST = -32600;

    /**
     * 标准码：方法不存在。
     */
    public static final int METHOD_NOT_FOUND = -32601;

    /**
     * 标准码：参数无效。
     */
    public static final int INVALID_PARAMS = -32602;

    /**
     * 标准码：内部错误。
     */
    public static final int INTERNAL_ERROR = -32603;

    private static final int CODE_UNAUTHENTICATED = -32011;

    private static final int CODE_PERMISSION_DENIED = -32012;

    private static final int CODE_NOT_FOUND = -32013;

    private static final int CODE_CONFLICT = -32014;

    private static final int CODE_FAILED_PRECONDITION = -32015;

    private static final int CODE_QUOTA_EXCEEDED = -32016;

    private static final int CODE_RATE_LIMITED = -32017;

    private static final int CODE_UPSTREAM_FAILED = -32018;

    private static final int CODE_UNAVAILABLE = -32019;

    private static final int CODE_TIMEOUT = -32020;

    private static final int CODE_PAYLOAD_TOO_LARGE = -32021;

    private static final int CODE_CANCELLED = -32022;

    private JsonRpcCodes() {

    }

    /**
     * 由语义类别得到 JSON-RPC 错误码。
     *
     * @param kind 语义类别
     * @return JSON-RPC 错误码
     */
    public static int codeOf(ErrorKind kind) {
        return switch (kind) {
            case INVALID_ARGUMENT -> INVALID_PARAMS;
            case UNAUTHENTICATED -> CODE_UNAUTHENTICATED;
            case PERMISSION_DENIED -> CODE_PERMISSION_DENIED;
            case NOT_FOUND -> CODE_NOT_FOUND;
            case CONFLICT -> CODE_CONFLICT;
            case FAILED_PRECONDITION -> CODE_FAILED_PRECONDITION;
            case QUOTA_EXCEEDED -> CODE_QUOTA_EXCEEDED;
            case RATE_LIMITED -> CODE_RATE_LIMITED;
            case UPSTREAM_FAILED -> CODE_UPSTREAM_FAILED;
            case UNAVAILABLE -> CODE_UNAVAILABLE;
            case TIMEOUT -> CODE_TIMEOUT;
            case PAYLOAD_TOO_LARGE -> CODE_PAYLOAD_TOO_LARGE;
            case CANCELLED -> CODE_CANCELLED;
            case UNIMPLEMENTED -> METHOD_NOT_FOUND;
            case INTERNAL -> INTERNAL_ERROR;
        };
    }

    /**
     * 由 JSON-RPC 错误码反查语义类别。
     *
     * <p>{@code -32700}、{@code -32600} 为请求不合法；表外的码为内部错误。</p>
     *
     * @param code JSON-RPC 错误码
     * @return 语义类别
     */
    public static ErrorKind kindOf(int code) {
        return switch (code) {
            case INVALID_PARAMS, PARSE_ERROR, INVALID_REQUEST -> ErrorKind.INVALID_ARGUMENT;
            case CODE_UNAUTHENTICATED -> ErrorKind.UNAUTHENTICATED;
            case CODE_PERMISSION_DENIED -> ErrorKind.PERMISSION_DENIED;
            case CODE_NOT_FOUND -> ErrorKind.NOT_FOUND;
            case CODE_CONFLICT -> ErrorKind.CONFLICT;
            case CODE_FAILED_PRECONDITION -> ErrorKind.FAILED_PRECONDITION;
            case CODE_QUOTA_EXCEEDED -> ErrorKind.QUOTA_EXCEEDED;
            case CODE_RATE_LIMITED -> ErrorKind.RATE_LIMITED;
            case CODE_UPSTREAM_FAILED -> ErrorKind.UPSTREAM_FAILED;
            case CODE_UNAVAILABLE -> ErrorKind.UNAVAILABLE;
            case CODE_TIMEOUT -> ErrorKind.TIMEOUT;
            case CODE_PAYLOAD_TOO_LARGE -> ErrorKind.PAYLOAD_TOO_LARGE;
            case CODE_CANCELLED -> ErrorKind.CANCELLED;
            case METHOD_NOT_FOUND -> ErrorKind.UNIMPLEMENTED;
            default -> ErrorKind.INTERNAL;
        };
    }
}
