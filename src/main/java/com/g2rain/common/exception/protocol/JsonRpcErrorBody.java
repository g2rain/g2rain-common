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
            JsonRpcCodes.codeOf(kind),
            message,
            Map.of(JsonRpcCodes.DATA_ERROR_CODE, localized.getErrorCode())
        ));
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
