package com.g2rain.common.exception.protocol;

import com.g2rain.common.exception.ErrorKind;
import com.g2rain.common.exception.FieldError;
import com.g2rain.common.exception.SystemErrorCode;
import com.g2rain.common.model.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@DisplayName("OpenAI 错误体测试")
class OpenAiErrorBodyTest {

    @Test
    @DisplayName("测试每个类别组装后再反查得到原类别")
    void testRoundTrip() {
        for (ErrorKind kind : ErrorKind.values()) {
            Result<Void> localized = Result.error(kind, "demo.code", "demo message");
            OpenAiErrorBody body = OpenAiErrorBody.of(localized);
            assertEquals(OpenAiErrorBody.Type.of(kind), body.error().type(), kind.name());
            assertEquals(kind, OpenAiErrorBody.kindOf(kind.httpStatus(), body.error().type().value()), kind.name());
        }
    }

    @Test
    @DisplayName("测试归并状态码与表外状态码反查")
    void testMergedAndFallbackStatuses() {
        assertKind(405, ErrorKind.INVALID_ARGUMENT);
        assertKind(406, ErrorKind.INVALID_ARGUMENT);
        assertKind(411, ErrorKind.INVALID_ARGUMENT);
        assertKind(414, ErrorKind.INVALID_ARGUMENT);
        assertKind(415, ErrorKind.INVALID_ARGUMENT);
        assertKind(416, ErrorKind.INVALID_ARGUMENT);
        assertKind(417, ErrorKind.INVALID_ARGUMENT);
        assertKind(426, ErrorKind.INVALID_ARGUMENT);
        assertKind(431, ErrorKind.INVALID_ARGUMENT);
        assertKind(505, ErrorKind.INVALID_ARGUMENT);
        assertKind(407, ErrorKind.UNAUTHENTICATED);
        assertKind(511, ErrorKind.UNAUTHENTICATED);
        assertKind(451, ErrorKind.PERMISSION_DENIED);
        assertKind(410, ErrorKind.NOT_FOUND);
        assertKind(423, ErrorKind.CONFLICT);
        assertKind(412, ErrorKind.FAILED_PRECONDITION);
        assertKind(428, ErrorKind.FAILED_PRECONDITION);
        assertKind(402, ErrorKind.QUOTA_EXCEEDED);
        assertKind(507, ErrorKind.QUOTA_EXCEEDED);
        assertKind(508, ErrorKind.INTERNAL);
        assertKind(424, ErrorKind.UPSTREAM_FAILED);
        assertKind(408, ErrorKind.TIMEOUT);
        assertEquals(ErrorKind.QUOTA_EXCEEDED,
            OpenAiErrorBody.kindOf(ErrorKind.RATE_LIMITED.httpStatus(), OpenAiErrorBody.Type.INSUFFICIENT_QUOTA.value()));
        assertEquals(ErrorKind.RATE_LIMITED,
            OpenAiErrorBody.kindOf(ErrorKind.RATE_LIMITED.httpStatus(), OpenAiErrorBody.Type.RATE_LIMIT.value()));
        assertEquals(ErrorKind.RATE_LIMITED, OpenAiErrorBody.kindOf(ErrorKind.RATE_LIMITED.httpStatus(), null));
        assertEquals(ErrorKind.INVALID_ARGUMENT, OpenAiErrorBody.kindOf(418, null));
        assertEquals(ErrorKind.INTERNAL, OpenAiErrorBody.kindOf(200, null));
        assertEquals(ErrorKind.INTERNAL, OpenAiErrorBody.kindOf(599, null));
    }

    @Test
    @DisplayName("测试字段错误取首个字段名与文案")
    void testFieldError() {
        Result<Void> localized = Result.error(ErrorKind.INVALID_ARGUMENT, "system.40001", "参数不能为空");
        FieldError first = new FieldError("messages", SystemErrorCode.PARAM_REQUIRED, "messages");
        FieldError second = new FieldError("model", SystemErrorCode.PARAM_REQUIRED, "model");
        localized.setFieldErrors(List.of(first, second));

        OpenAiErrorBody body = OpenAiErrorBody.of(localized);
        assertEquals("messages", body.error().param());
        assertEquals(first.getErrorMessage(), body.error().message());
        assertEquals("system.40001", body.error().code());
    }

    @Test
    @DisplayName("测试换错误码只改 code")
    void testWithCode() {
        Result<Void> localized = Result.error(ErrorKind.INVALID_ARGUMENT, "model_nexus.40011", "上游拒绝");
        OpenAiErrorBody body = OpenAiErrorBody.of(localized);
        OpenAiErrorBody updated = body.withCode("context_length_exceeded");

        assertEquals("context_length_exceeded", updated.error().code());
        assertEquals(body.error().message(), updated.error().message());
        assertEquals(body.error().type(), updated.error().type());
        assertEquals(body.error().param(), updated.error().param());
        assertNull(updated.error().param());
        assertEquals("model_nexus.40011", body.error().code());
    }

    @Test
    @DisplayName("测试类别为空时按内部错误组装")
    void testMissingKind() {
        Result<Void> localized = Result.error(ErrorKind.NOT_FOUND, "system.40401", "不存在");
        localized.setErrorKind(null);
        OpenAiErrorBody body = OpenAiErrorBody.of(localized);
        assertEquals(OpenAiErrorBody.Type.SERVER, body.error().type());
    }

    private static void assertKind(int status, ErrorKind kind) {
        assertEquals(kind, OpenAiErrorBody.kindOf(status, null), String.valueOf(status));
    }
}
