package com.g2rain.common.exception;

/**
 * 错误的语义类别：决定各协议下的状态码，以及调用方能否立即重试。
 *
 * <p>每个 {@link ErrorCode} 必须声明类别，任何代码都不从错误码编号推断语义。
 * 例：{@code SystemErrorCode.RESOURCE_NOT_FOUND.kind()} 为 {@link #NOT_FOUND}，
 * 在 OpenAI 协议下输出 404。</p>
 *
 * <p>类别是封闭全集，新错误码归入最接近的类别，不为单个业务新增类别。</p>
 *
 * @author alpha
 * @since 2026/12/7
 */
public enum ErrorKind {

    /**
     * 请求本身不合法：缺参、格式或取值错误、请求方法或媒体类型不支持。
     */
    INVALID_ARGUMENT(400, false),

    /**
     * 未登录，或凭证无效、过期、已吊销。
     */
    UNAUTHENTICATED(401, false),

    /**
     * 已登录但无权执行。
     */
    PERMISSION_DENIED(403, false),

    /**
     * 目标不存在。
     */
    NOT_FOUND(404, false),

    /**
     * 与现有数据或当前状态冲突：重复、修订号已变化、当前状态不允许该操作。
     */
    CONFLICT(409, false),

    /**
     * 请求体或上传的文件超过上限。
     */
    PAYLOAD_TOO_LARGE(413, false),

    /**
     * 请求合法，但依赖的配置或前置条件不满足，需先处理再重试：未配置、未启用、不支持、规则校验未通过。
     */
    FAILED_PRECONDITION(422, false),

    /**
     * 额度用尽。
     */
    QUOTA_EXCEEDED(429, false),

    /**
     * 频率超限，需退避后再试。
     */
    RATE_LIMITED(429, false),

    /**
     * 调用方主动取消；已执行的部分是否生效不确定。
     */
    CANCELLED(499, false),

    /**
     * 服务内部错误。
     */
    INTERNAL(500, false),

    /**
     * 接口或能力未实现，或当前部署不提供。
     */
    UNIMPLEMENTED(501, false),

    /**
     * 依赖的服务返回失败。
     */
    UPSTREAM_FAILED(502, true),

    /**
     * 依赖或自身暂不可用。
     */
    UNAVAILABLE(503, true),

    /**
     * 超时；写操作的结果不确定。
     */
    TIMEOUT(504, false);

    /**
     * 对应的 HTTP 状态码。
     */
    private final int httpStatus;

    /**
     * 不改请求、立即重试是否有可能成功且没有副作用风险。
     */
    private final boolean retryable;

    /**
     * 构造语义类别。
     *
     * @param httpStatus 对应的 HTTP 状态码
     * @param retryable  不改请求、立即重试是否有可能成功且没有副作用风险
     */
    ErrorKind(int httpStatus, boolean retryable) {
        this.httpStatus = httpStatus;
        this.retryable = retryable;
    }

    /**
     * 对应的 HTTP 状态码。
     *
     * @return HTTP 状态码
     */
    public int httpStatus() {
        return httpStatus;
    }

    /**
     * 不改请求、立即重试是否有可能成功且没有副作用风险。
     *
     * @return 可立即重试时为 {@code true}
     */
    public boolean retryable() {
        return retryable;
    }
}
