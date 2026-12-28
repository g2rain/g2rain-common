package com.g2rain.common.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("错误语义类别测试")
class ErrorKindTest {

    @Test
    @DisplayName("测试类别数量、状态码与可否立即重试")
    void testHttpStatusAndRetryable() {
        assertEquals(15, ErrorKind.values().length);
        assertKind(ErrorKind.INVALID_ARGUMENT, 400, false);
        assertKind(ErrorKind.UNAUTHENTICATED, 401, false);
        assertKind(ErrorKind.PERMISSION_DENIED, 403, false);
        assertKind(ErrorKind.NOT_FOUND, 404, false);
        assertKind(ErrorKind.PAYLOAD_TOO_LARGE, 413, false);
        assertKind(ErrorKind.CONFLICT, 409, false);
        assertKind(ErrorKind.FAILED_PRECONDITION, 422, false);
        assertKind(ErrorKind.QUOTA_EXCEEDED, 429, false);
        assertKind(ErrorKind.RATE_LIMITED, 429, false);
        assertKind(ErrorKind.CANCELLED, 499, false);
        assertKind(ErrorKind.INTERNAL, 500, false);
        assertKind(ErrorKind.UNIMPLEMENTED, 501, false);
        assertKind(ErrorKind.UPSTREAM_FAILED, 502, true);
        assertKind(ErrorKind.UNAVAILABLE, 503, true);
        assertKind(ErrorKind.TIMEOUT, 504, false);
    }

    @Test
    @DisplayName("测试系统错误码类别")
    void testSystemErrorCodeKinds() {
        assertEquals(ErrorKind.INVALID_ARGUMENT, SystemErrorCode.PARAM_INVALID.kind());
        assertEquals(ErrorKind.INVALID_ARGUMENT, SystemErrorCode.PARAM_REQUIRED.kind());
        assertEquals(ErrorKind.INVALID_ARGUMENT, SystemErrorCode.PARAM_EXCEEDS_RANGE.kind());
        assertEquals(ErrorKind.INVALID_ARGUMENT, SystemErrorCode.PARAM_EXCEEDS_SIZE.kind());
        assertEquals(ErrorKind.INVALID_ARGUMENT, SystemErrorCode.PARAM_INVALID_FORMAT.kind());
        assertEquals(ErrorKind.INVALID_ARGUMENT, SystemErrorCode.PARAM_TYPE_MISMATCH.kind());
        assertEquals(ErrorKind.INVALID_ARGUMENT, SystemErrorCode.REQUEST_BINDING_ERROR.kind());
        assertEquals(ErrorKind.UNAUTHENTICATED, SystemErrorCode.AUTH_CODE_INVALID.kind());
        assertEquals(ErrorKind.INVALID_ARGUMENT, SystemErrorCode.PARAM_VAL_INVALID.kind());
        assertEquals(ErrorKind.INVALID_ARGUMENT, SystemErrorCode.METHOD_NOT_SUPPORTED.kind());
        assertEquals(ErrorKind.INVALID_ARGUMENT, SystemErrorCode.MEDIA_TYPE_NOT_ACCEPTABLE.kind());
        assertEquals(ErrorKind.INVALID_ARGUMENT, SystemErrorCode.MEDIA_TYPE_NOT_SUPPORTED.kind());
        assertEquals(ErrorKind.NOT_FOUND, SystemErrorCode.RESOURCE_NOT_FOUND.kind());
        assertEquals(ErrorKind.UNAUTHENTICATED, SystemErrorCode.UNAUTHENTICATED.kind());
        assertEquals(ErrorKind.PERMISSION_DENIED, SystemErrorCode.UNAUTHORIZED.kind());
        assertEquals(ErrorKind.INTERNAL, SystemErrorCode.SYSTEM_INTERNAL_ERROR.kind());
        assertEquals(ErrorKind.INTERNAL, SystemErrorCode.DATABASE_ERROR.kind());
        assertEquals(ErrorKind.UPSTREAM_FAILED, SystemErrorCode.REMOTE_SERVICE_ERROR.kind());
        assertEquals(ErrorKind.UNAVAILABLE, SystemErrorCode.CACHE_ERROR.kind());
        assertEquals(ErrorKind.INTERNAL, SystemErrorCode.DESERIALIZER_NOT_AVAILABLE.kind());
        assertEquals(ErrorKind.INTERNAL, SystemErrorCode.JSON_SERIALIZER_ERROR.kind());
        assertEquals(ErrorKind.INTERNAL, SystemErrorCode.JWT_KEY_PAIR_NON_EXIST.kind());
        assertEquals(ErrorKind.INTERNAL, SystemErrorCode.GENERATE_JWT_ERROR.kind());
        assertEquals(ErrorKind.UNAUTHENTICATED, SystemErrorCode.PARSE_JWT_ERROR.kind());
        assertEquals(ErrorKind.INTERNAL, SystemErrorCode.CREATE_DATA_ERROR.kind());
        assertEquals(ErrorKind.CONFLICT, SystemErrorCode.UPDATE_DATA_ERROR.kind());
        assertEquals(ErrorKind.CONFLICT, SystemErrorCode.DATA_EXISTS.kind());
        assertEquals(ErrorKind.NOT_FOUND, SystemErrorCode.DATA_NOT_EXISTS.kind());
        assertEquals(ErrorKind.INVALID_ARGUMENT, SystemErrorCode.DATA_CONSTRAINT_VIOLATED.kind());
        assertEquals(ErrorKind.INTERNAL, SystemErrorCode.SECRET_CIPHER_ERROR.kind());
    }

    private static void assertKind(ErrorKind kind, int httpStatus, boolean retryable) {
        assertEquals(httpStatus, kind.httpStatus());
        assertEquals(retryable, kind.retryable());
    }
}
