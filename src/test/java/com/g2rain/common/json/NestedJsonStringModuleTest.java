package com.g2rain.common.json;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("嵌套 JSON 字符串模块测试")
class NestedJsonStringModuleTest {

    private JsonCodec codec;

    @BeforeEach
    void setUp() {
        codec = JsonCodecBuilder.builder()
            .withDefaults()
            .withConfig(builder -> builder.addModule(new NestedJsonStringModule()))
            .build();
    }

    @Test
    @DisplayName("JsonNode：对象字段里的嵌套 JSON 字符串")
    void nodeNestedObjectField() {
        JsonNode root = codec.str2obj("{\"params\":\"{\\\"id\\\":1,\\\"name\\\":\\\"t\\\"}\"}", JsonNode.class);
        assertTrue(root.get("params").isObject());
        assertEquals(1, root.get("params").get("id").asInt());
        assertEquals("t", root.get("params").get("name").asString());
    }

    @Test
    @DisplayName("JsonNode：数组元素里的嵌套 JSON 字符串")
    void nodeNestedArrayElement() {
        JsonNode root = codec.str2obj("{\"items\":[\"{\\\"a\\\":1}\",\"{\\\"a\\\":2}\"]}", JsonNode.class);
        assertTrue(root.get("items").isArray());
        assertEquals(1, root.get("items").get(0).get("a").asInt());
        assertEquals(2, root.get("items").get(1).get("a").asInt());
    }

    @Test
    @DisplayName("JsonNode：字符串里再套字符串（两层）")
    void nodeDoubleNestedString() {
        // outer.params 是字符串，其内容里 inner 又是字符串 JSON
        String json = "{\"params\":\"{\\\"inner\\\":\\\"{\\\\\\\"x\\\\\\\":9}\\\"}\"}";
        JsonNode root = codec.str2obj(json, JsonNode.class);
        assertTrue(root.get("params").isObject());
        assertTrue(root.get("params").get("inner").isObject());
        assertEquals(9, root.get("params").get("inner").get("x").asInt());
    }

    @Test
    @DisplayName("JsonNode：不是合法 JSON 的字符串原样保留")
    void nodePlainStringKept() {
        JsonNode root = codec.str2obj("{\"msg\":\"hello {world}\"}", JsonNode.class);
        assertTrue(root.get("msg").isString());
        assertEquals("hello {world}", root.get("msg").asString());
    }

    @Test
    @DisplayName("JsonNode：数字原文保留 1e5 / 1.50")
    void nodeRawNumbers() {
        JsonNode root = codec.str2obj("{\"a\":1e5,\"b\":1.50}", JsonNode.class);
        assertInstanceOf(RawNumberNode.class, root.get("a"));
        assertInstanceOf(RawNumberNode.class, root.get("b"));
        assertEquals("{\"a\":1e5,\"b\":1.50}", codec.obj2str(root));
    }

    @Test
    @DisplayName("Object：对象字段里的嵌套 JSON 字符串")
    void objectNestedObjectField() {
        Map<String, Object> root = codec.str2obj(
            "{\"params\":\"{\\\"id\\\":1,\\\"name\\\":\\\"t\\\"}\"}",
            new TypeReference<>() {
            });
        assertInstanceOf(Map.class, root.get("params"));
        @SuppressWarnings("unchecked")
        Map<String, Object> params = (Map<String, Object>) root.get("params");
        assertEquals(1, ((Number) params.get("id")).intValue());
        assertEquals("t", params.get("name"));
    }

    @Test
    @DisplayName("Object：数组元素里的嵌套 JSON 字符串")
    void objectNestedArrayElement() {
        Map<String, Object> root = codec.str2obj(
            "{\"items\":[\"{\\\"a\\\":1}\",\"{\\\"a\\\":2}\"]}",
            new TypeReference<>() {
            });
        assertInstanceOf(List.class, root.get("items"));
        @SuppressWarnings("unchecked")
        List<Object> items = (List<Object>) root.get("items");
        assertInstanceOf(Map.class, items.get(0));
        assertEquals(1, ((Number) ((Map<?, ?>) items.get(0)).get("a")).intValue());
    }

    @Test
    @DisplayName("Object：字符串里再套字符串（两层）")
    void objectDoubleNestedString() {
        String json = "{\"params\":\"{\\\"inner\\\":\\\"{\\\\\\\"x\\\\\\\":9}\\\"}\"}";
        Map<String, Object> root = codec.str2obj(json, new TypeReference<>() {
        });
        @SuppressWarnings("unchecked")
        Map<String, Object> params = (Map<String, Object>) root.get("params");
        assertInstanceOf(Map.class, params.get("inner"));
        @SuppressWarnings("unchecked")
        Map<String, Object> inner = (Map<String, Object>) params.get("inner");
        assertEquals(9, ((Number) inner.get("x")).intValue());
    }

    @Test
    @DisplayName("Object：不是合法 JSON 的字符串原样保留")
    void objectPlainStringKept() {
        Map<String, Object> root = codec.str2obj(
            "{\"msg\":\"hello {world}\"}",
            new TypeReference<>() {
            });
        assertEquals("hello {world}", root.get("msg"));
    }

    @Test
    @DisplayName("Object：数字仍为 Number（Object 路径不经 RawNumberNode）")
    void objectNumbers() {
        Map<String, Object> root = codec.str2obj(
            "{\"a\":1e5,\"b\":1.50}",
            new TypeReference<>() {
            });
        assertInstanceOf(Number.class, root.get("a"));
        assertInstanceOf(Number.class, root.get("b"));
        assertEquals(100000.0, ((Number) root.get("a")).doubleValue(), 0.0);
        assertEquals(1.5, ((Number) root.get("b")).doubleValue(), 0.0);
    }
}
