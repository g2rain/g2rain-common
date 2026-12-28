package com.g2rain.common.exception.protocol;

import com.g2rain.common.exception.ErrorKind;
import com.g2rain.common.model.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@DisplayName("JSON-RPC 错误体测试")
class JsonRpcErrorBodyTest {

    @Test
    @DisplayName("每个类别映射到对应错误码，data 携带 g2rain 错误码")
    void mapsKindToCode() {
        for (ErrorKind kind : ErrorKind.values()) {
            Result<Void> localized = Result.error(kind, "mcp.40003", "未知工具");
            JsonRpcErrorBody body = JsonRpcErrorBody.of(1, localized);

            assertEquals(JsonRpcErrorBody.VERSION, body.jsonrpc());
            assertEquals(1, body.id());
            assertEquals(JsonRpcErrorBody.codeOf(kind), body.error().code());
            assertEquals("未知工具", body.error().message());
            assertEquals("mcp.40003", body.error().data().get(JsonRpcErrorBody.DATA_ERROR_CODE));
        }
    }

    @Test
    @DisplayName("类别或文案为空时回落")
    void fallsBackWhenKindOrMessageMissing() {
        Result<Void> localized = Result.error(ErrorKind.NOT_FOUND, "mcp.40003", " ");
        localized.setErrorKind(null);

        JsonRpcErrorBody body = JsonRpcErrorBody.of(null, localized);

        assertEquals(JsonRpcErrorBody.INTERNAL_ERROR, body.error().code());
        assertEquals("mcp.40003", body.error().message());
        assertNull(body.id());
    }

    @Test
    @DisplayName("解析数字、长整数、字符串、缺失与非 JSON 的 id")
    void readsRequestId() {
        assertEquals(7, JsonRpcErrorBody.requestIdOf("{\"id\":7}"));
        assertEquals(Integer.MAX_VALUE, JsonRpcErrorBody.requestIdOf("{\"id\":2147483647}"));
        assertEquals(2147483648L, JsonRpcErrorBody.requestIdOf("{\"id\":2147483648}"));
        assertEquals("abc", JsonRpcErrorBody.requestIdOf("{\"id\":\"abc\"}"));
        assertNull(JsonRpcErrorBody.requestIdOf("{\"method\":\"tools/list\"}"));
        assertNull(JsonRpcErrorBody.requestIdOf("{\"id\":null}"));
        assertNull(JsonRpcErrorBody.requestIdOf("{\"id\":true}"));
        assertNull(JsonRpcErrorBody.requestIdOf("not-json"));
        assertNull(JsonRpcErrorBody.requestIdOf(null));
        assertNull(JsonRpcErrorBody.requestIdOf("  "));
    }

    @Test
    @DisplayName("测试每个类别编码后再反查得到原类别")
    void testRoundTrip() {
        for (ErrorKind kind : ErrorKind.values()) {
            assertEquals(kind, JsonRpcErrorBody.kindOf(JsonRpcErrorBody.codeOf(kind)), kind.name());
        }
    }

    @Test
    @DisplayName("测试标准码与未知码反查")
    void testStandardAndUnknownCodes() {
        assertEquals(ErrorKind.INVALID_ARGUMENT, JsonRpcErrorBody.kindOf(JsonRpcErrorBody.PARSE_ERROR));
        assertEquals(ErrorKind.INVALID_ARGUMENT, JsonRpcErrorBody.kindOf(JsonRpcErrorBody.INVALID_REQUEST));
        assertEquals(ErrorKind.INVALID_ARGUMENT, JsonRpcErrorBody.kindOf(JsonRpcErrorBody.INVALID_PARAMS));
        assertEquals(ErrorKind.UNIMPLEMENTED, JsonRpcErrorBody.kindOf(JsonRpcErrorBody.METHOD_NOT_FOUND));
        assertEquals(ErrorKind.INTERNAL, JsonRpcErrorBody.kindOf(JsonRpcErrorBody.INTERNAL_ERROR));
        assertEquals(ErrorKind.INTERNAL, JsonRpcErrorBody.kindOf(-32000));
        assertEquals(ErrorKind.INTERNAL, JsonRpcErrorBody.kindOf(-32001));
        assertEquals(ErrorKind.INTERNAL, JsonRpcErrorBody.kindOf(-32002));
        assertEquals(ErrorKind.INTERNAL, JsonRpcErrorBody.kindOf(0));
        assertEquals("errorCode", JsonRpcErrorBody.DATA_ERROR_CODE);
    }
}
