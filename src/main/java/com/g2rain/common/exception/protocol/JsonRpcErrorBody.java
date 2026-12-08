package com.g2rain.common.exception.protocol;

import com.g2rain.common.exception.ErrorKind;
import com.g2rain.common.json.JsonCodecFactory;
import com.g2rain.common.model.Result;
import com.g2rain.common.utils.Strings;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

import java.util.Map;
import java.util.Objects;

/**
 * JSON-RPC 错误响应体：{@code {"jsonrpc":"2.0","id":…,"error":{"code","message","data"}}}。
 *
 * <p>例：{@code JsonRpcErrorBody.of(JsonRpcErrorBody.requestIdOf(body), localized)}。</p>
 *
 * @param jsonrpc 协议版本，固定为 {@link #VERSION}
 * @param id      请求 id；无法确定时为 {@code null}
 * @param error   错误详情
 * @author alpha
 * @since 2026/12/7
 */
@SuppressWarnings("SpellCheckingInspection")
public record JsonRpcErrorBody(String jsonrpc, @Nullable Object id, Detail error) {

    /**
     * JSON-RPC 协议版本。
     */
    public static final String VERSION = "2.0";

    /**
     * 请求体里 id 的键名。
     */
    private static final String ID = "id";

    /**
     * 错误详情：code 为 JSON-RPC 错误码，data 携带 g2rain 错误码。
     *
     * @param code    JSON-RPC 错误码
     * @param message 本地化文案；为空时用 g2rain 错误码
     * @param data    附加数据，含 g2rain 错误码
     */
    public record Detail(int code, String message, Map<String, Object> data) {

    }

    /**
     * 由本地化后的结果组装错误体。
     *
     * @param id        请求 id；可为 {@code null}
     * @param localized 本地化后的结果；类别为空时按 {@link ErrorKind#INTERNAL}
     * @return JSON-RPC 错误体
     */
    public static JsonRpcErrorBody of(@Nullable Object id, Result<Void> localized) {
        ErrorKind kind = localized.getErrorKind();
        if (Objects.isNull(kind)) {
            kind = ErrorKind.INTERNAL;
        }
        String message = localized.getErrorMessage();
        if (Strings.isBlank(message)) {
            message = localized.getErrorCode();
        }
        return new JsonRpcErrorBody(VERSION, id, new Detail(
            codeOf(kind),
            message,
            Map.of(DATA_ERROR_CODE, localized.getErrorCode())
        ));
    }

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

    /**
     * 自定义码在 {@code -32000}～{@code -32099}，避开 {@code -32000}、{@code -32001}、{@code -32002}。只对 g2rain 自己的服务端生效。
     */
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

    /**
     * 从请求体取 JSON-RPC {@code id}。
     *
     * <p>数字在 {@code int} 范围内返回 {@link Integer}，否则返回 {@link Long}；字符串原样返回。
     * 请求体为空、不是 JSON、没有 {@code id} 或类型不对时返回 {@code null}。</p>
     *
     * @param body 请求体；可为 {@code null}
     * @return 请求 id；取不到时为 {@code null}
     */
    public static @Nullable Object requestIdOf(@Nullable String body) {
        if (Strings.isBlank(body)) {
            return null;
        }

        try {
            JsonNode root = JsonCodecFactory.instance().str2obj(body, JsonNode.class);
            if (Objects.isNull(root)) {
                return null;
            }

            JsonNode idNode = root.get(ID);
            if (Objects.isNull(idNode) || idNode.isNull() || idNode.isMissingNode()) {
                return null;
            }

            if (idNode.isNumber()) {
                long value = idNode.longValue();
                if (value >= Integer.MIN_VALUE && value <= Integer.MAX_VALUE) {
                    return (int) value;
                }
                return value;
            }

            if (idNode.isString()) {
                return idNode.asString();
            }
        } catch (RuntimeException _) {
            return null;
        }

        return null;
    }
}
