package com.g2rain.common.exception.protocol;

import com.fasterxml.jackson.annotation.JsonValue;
import com.g2rain.common.exception.ErrorKind;
import com.g2rain.common.exception.FieldError;
import com.g2rain.common.model.Result;
import com.g2rain.common.utils.Collections;
import com.g2rain.common.utils.Strings;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * OpenAI 兼容的错误响应体：{@code {"error":{"message","type","param","code"}}}。
 *
 * <p>例：{@code OpenAiErrorBody.of(localized)}，localized 为本地化后的 {@link Result}；
 * 调用方收到错误时用 {@code OpenAiErrorBody.kindOf(429, "insufficient_quota")} 得到 {@link ErrorKind#QUOTA_EXCEEDED}。</p>
 *
 * <p>状态码与类别：</p>
 * <ul>
 *     <li>400、405、406、411、414、415、416、417、426、431、505 → 请求不合法</li>
 *     <li>401、407、511 → 未登录或凭证无效</li>
 *     <li>403、451 → 已登录但无权执行</li>
 *     <li>404、410 → 目标不存在</li>
 *     <li>409、423 → 与现有数据或当前状态冲突</li>
 *     <li>412、422、428 → 前置条件不满足</li>
 *     <li>413 → 请求体或上传的文件超过上限</li>
 *     <li>402、507 → 额度用尽</li>
 *     <li>429 → 频率超限；type 为 insufficient_quota 时为额度用尽</li>
 *     <li>499 → 调用方主动取消</li>
 *     <li>500、508 → 服务内部错误</li>
 *     <li>501 → 接口或能力未实现</li>
 *     <li>424、502 → 依赖的服务返回失败</li>
 *     <li>503 → 依赖或自身暂不可用</li>
 *     <li>408、504 → 超时</li>
 * </ul>
 *
 * @param error 错误详情
 * @author alpha
 * @since 2026/12/7
 */
public record OpenAiErrorBody(Detail error) {

    /**
     * 客户端错误状态码下界。
     */
    private static final int CLIENT_ERROR_MIN = 400;

    /**
     * 客户端错误状态码上界。
     */
    private static final int CLIENT_ERROR_MAX = 499;

    /**
     * 请求不合法。
     */
    private static final int HTTP_BAD_REQUEST = 400;

    /**
     * 未登录或凭证无效。
     */
    private static final int HTTP_UNAUTHORIZED = 401;

    /**
     * 需要先付款，归入额度用尽。
     */
    private static final int HTTP_PAYMENT_REQUIRED = 402;

    /**
     * 已登录但无权执行。
     */
    private static final int HTTP_FORBIDDEN = 403;

    /**
     * 目标不存在。
     */
    private static final int HTTP_NOT_FOUND = 404;

    /**
     * 请求方法不被支持。
     */
    private static final int HTTP_METHOD_NOT_ALLOWED = 405;

    /**
     * 响应类型不被接受。
     */
    private static final int HTTP_NOT_ACCEPTABLE = 406;

    /**
     * 需要代理认证。
     */
    private static final int HTTP_PROXY_AUTHENTICATION_REQUIRED = 407;

    /**
     * 请求超时。
     */
    private static final int HTTP_REQUEST_TIMEOUT = 408;

    /**
     * 与现有数据或当前状态冲突。
     */
    private static final int HTTP_CONFLICT = 409;

    /**
     * 目标已不存在。
     */
    private static final int HTTP_GONE = 410;

    /**
     * 缺少 Content-Length。
     */
    private static final int HTTP_LENGTH_REQUIRED = 411;

    /**
     * 前置条件失败。
     */
    private static final int HTTP_PRECONDITION_FAILED = 412;

    /**
     * 请求体超过上限。
     */
    private static final int HTTP_CONTENT_TOO_LARGE = 413;

    /**
     * 请求 URI 过长。
     */
    private static final int HTTP_URI_TOO_LONG = 414;

    /**
     * 请求体媒体类型不支持。
     */
    private static final int HTTP_UNSUPPORTED_MEDIA_TYPE = 415;

    /**
     * 请求范围无法满足。
     */
    private static final int HTTP_RANGE_NOT_SATISFIABLE = 416;

    /**
     * Expect 无法满足。
     */
    private static final int HTTP_EXPECTATION_FAILED = 417;

    /**
     * 前置条件不满足。
     */
    private static final int HTTP_UNPROCESSABLE_CONTENT = 422;

    /**
     * 资源被锁定。
     */
    private static final int HTTP_LOCKED = 423;

    /**
     * 依赖的操作失败。
     */
    private static final int HTTP_FAILED_DEPENDENCY = 424;

    /**
     * 需要升级协议。
     */
    private static final int HTTP_UPGRADE_REQUIRED = 426;

    /**
     * 需要满足前置条件。
     */
    private static final int HTTP_PRECONDITION_REQUIRED = 428;

    /**
     * 频率超限。
     */
    private static final int HTTP_TOO_MANY_REQUESTS = 429;

    /**
     * 请求头过大。
     */
    private static final int HTTP_REQUEST_HEADER_FIELDS_TOO_LARGE = 431;

    /**
     * 因法律原因不可用，归入无权执行。
     */
    private static final int HTTP_UNAVAILABLE_FOR_LEGAL_REASONS = 451;

    /**
     * 调用方主动取消。
     */
    private static final int HTTP_CLIENT_CLOSED_REQUEST = 499;

    /**
     * 服务内部错误。
     */
    private static final int HTTP_INTERNAL_SERVER_ERROR = 500;

    /**
     * 接口或能力未实现。
     */
    private static final int HTTP_NOT_IMPLEMENTED = 501;

    /**
     * 依赖的服务返回失败。
     */
    private static final int HTTP_BAD_GATEWAY = 502;

    /**
     * 依赖或自身暂不可用。
     */
    private static final int HTTP_SERVICE_UNAVAILABLE = 503;

    /**
     * 超时。
     */
    private static final int HTTP_GATEWAY_TIMEOUT = 504;

    /**
     * HTTP 版本不支持，归入请求不合法。
     */
    private static final int HTTP_VERSION_NOT_SUPPORTED = 505;

    /**
     * 存储空间不足，归入额度用尽。
     */
    private static final int HTTP_INSUFFICIENT_STORAGE = 507;

    /**
     * 检测到循环，归入内部错误。
     */
    private static final int HTTP_LOOP_DETECTED = 508;

    /**
     * 需要网络认证。
     */
    private static final int HTTP_NETWORK_AUTHENTICATION_REQUIRED = 511;

    /**
     * OpenAI 错误体的 {@code type} 取值。
     */
    public enum Type {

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

        Type(String value) {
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
        public static Type of(ErrorKind kind) {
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

    /**
     * 错误详情。
     *
     * @param message 本地化后的错误说明
     * @param type    错误类型
     * @param param   出错的参数名；没有时为空
     * @param code    错误码
     */
    public record Detail(String message, Type type, @Nullable String param, String code) {

    }

    /**
     * 由本地化后的 {@link Result} 组装错误体。
     *
     * @param localized 本地化后的结果；类别为空时按 {@link ErrorKind#INTERNAL}
     * @return OpenAI 错误体
     */
    public static OpenAiErrorBody of(Result<Void> localized) {
        ErrorKind kind = localized.getErrorKind();
        if (Objects.isNull(kind)) {
            kind = ErrorKind.INTERNAL;
        }
        String message = localized.getErrorMessage();
        String param = null;
        List<FieldError> fieldErrors = localized.getFieldErrors();
        if (Collections.isNotEmpty(fieldErrors)) {
            FieldError first = fieldErrors.getFirst();
            param = first.getField();
            if (Strings.isNotEmpty(first.getErrorMessage())) {
                message = first.getErrorMessage();
            }
        }
        return new OpenAiErrorBody(new Detail(message, Type.of(kind), param, localized.getErrorCode()));
    }

    /**
     * 换掉错误码，其余字段不变。
     *
     * @param code 新的错误码
     * @return 新的错误体
     */
    public OpenAiErrorBody withCode(String code) {
        return new OpenAiErrorBody(new Detail(error.message(), error.type(), error.param(), code));
    }

    /**
     * 由 HTTP 状态码与 OpenAI {@code type} 反查语义类别。
     *
     * <p>429 看 {@code type}：{@code insufficient_quota} 为额度用尽，其余为频率超限。
     * 表外的 4xx 为请求不合法，其余为内部错误。</p>
     *
     * @param status HTTP 状态码
     * @param type   OpenAI {@code type}，可为 {@code null}
     * @return 语义类别
     */
    public static ErrorKind kindOf(int status, @Nullable String type) {
        if (status == HTTP_TOO_MANY_REQUESTS) {
            if (Objects.equals(Type.INSUFFICIENT_QUOTA.value(), type)) {
                return ErrorKind.QUOTA_EXCEEDED;
            }
            return ErrorKind.RATE_LIMITED;
        }
        return switch (status) {
            case HTTP_BAD_REQUEST, HTTP_METHOD_NOT_ALLOWED, HTTP_NOT_ACCEPTABLE, HTTP_LENGTH_REQUIRED,
                HTTP_URI_TOO_LONG, HTTP_UNSUPPORTED_MEDIA_TYPE, HTTP_RANGE_NOT_SATISFIABLE,
                HTTP_EXPECTATION_FAILED, HTTP_UPGRADE_REQUIRED, HTTP_REQUEST_HEADER_FIELDS_TOO_LARGE,
                HTTP_VERSION_NOT_SUPPORTED -> ErrorKind.INVALID_ARGUMENT;
            case HTTP_UNAUTHORIZED, HTTP_PROXY_AUTHENTICATION_REQUIRED, HTTP_NETWORK_AUTHENTICATION_REQUIRED ->
                ErrorKind.UNAUTHENTICATED;
            case HTTP_FORBIDDEN, HTTP_UNAVAILABLE_FOR_LEGAL_REASONS -> ErrorKind.PERMISSION_DENIED;
            case HTTP_NOT_FOUND, HTTP_GONE -> ErrorKind.NOT_FOUND;
            case HTTP_CONFLICT, HTTP_LOCKED -> ErrorKind.CONFLICT;
            case HTTP_PRECONDITION_FAILED, HTTP_UNPROCESSABLE_CONTENT, HTTP_PRECONDITION_REQUIRED ->
                ErrorKind.FAILED_PRECONDITION;
            case HTTP_CONTENT_TOO_LARGE -> ErrorKind.PAYLOAD_TOO_LARGE;
            case HTTP_PAYMENT_REQUIRED, HTTP_INSUFFICIENT_STORAGE -> ErrorKind.QUOTA_EXCEEDED;
            case HTTP_CLIENT_CLOSED_REQUEST -> ErrorKind.CANCELLED;
            case HTTP_INTERNAL_SERVER_ERROR, HTTP_LOOP_DETECTED -> ErrorKind.INTERNAL;
            case HTTP_NOT_IMPLEMENTED -> ErrorKind.UNIMPLEMENTED;
            case HTTP_FAILED_DEPENDENCY, HTTP_BAD_GATEWAY -> ErrorKind.UPSTREAM_FAILED;
            case HTTP_SERVICE_UNAVAILABLE -> ErrorKind.UNAVAILABLE;
            case HTTP_REQUEST_TIMEOUT, HTTP_GATEWAY_TIMEOUT -> ErrorKind.TIMEOUT;
            default -> {
                if (status >= CLIENT_ERROR_MIN && status <= CLIENT_ERROR_MAX) {
                    yield ErrorKind.INVALID_ARGUMENT;
                }
                yield ErrorKind.INTERNAL;
            }
        };
    }
}
