package com.g2rain.common.exception.protocol;

import com.g2rain.common.exception.ErrorKind;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("JSON-RPC 错误码测试")
class JsonRpcCodesTest {

    @Test
    @DisplayName("测试每个类别编码后再反查得到原类别")
    void testRoundTrip() {
        for (ErrorKind kind : ErrorKind.values()) {
            assertEquals(kind, JsonRpcCodes.kindOf(JsonRpcCodes.codeOf(kind)), kind.name());
        }
    }

    @Test
    @DisplayName("测试标准码与未知码反查")
    void testStandardAndUnknownCodes() {
        assertEquals(ErrorKind.INVALID_ARGUMENT, JsonRpcCodes.kindOf(JsonRpcCodes.PARSE_ERROR));
        assertEquals(ErrorKind.INVALID_ARGUMENT, JsonRpcCodes.kindOf(JsonRpcCodes.INVALID_REQUEST));
        assertEquals(ErrorKind.INVALID_ARGUMENT, JsonRpcCodes.kindOf(JsonRpcCodes.INVALID_PARAMS));
        assertEquals(ErrorKind.UNIMPLEMENTED, JsonRpcCodes.kindOf(JsonRpcCodes.METHOD_NOT_FOUND));
        assertEquals(ErrorKind.INTERNAL, JsonRpcCodes.kindOf(JsonRpcCodes.INTERNAL_ERROR));
        assertEquals(ErrorKind.INTERNAL, JsonRpcCodes.kindOf(-32000));
        assertEquals(ErrorKind.INTERNAL, JsonRpcCodes.kindOf(-32001));
        assertEquals(ErrorKind.INTERNAL, JsonRpcCodes.kindOf(-32002));
        assertEquals(ErrorKind.INTERNAL, JsonRpcCodes.kindOf(0));
        assertEquals("errorCode", JsonRpcCodes.DATA_ERROR_CODE);
    }
}
