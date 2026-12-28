package com.g2rain.common.json;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("JSON编解码器测试")
class JsonCodecTest {

    private JsonCodec jsonCodec;

    @BeforeEach
    void setUp() {
        jsonCodec = new JsonCodec(JsonMapper.builder().build());
    }

    @Test
    @DisplayName("测试对象转字符串")
    void testObj2str() {
        // 测试null值
        assertNull(jsonCodec.obj2str(null));

        // 测试字符串
        assertEquals("test", jsonCodec.obj2str("test"));

        // 测试对象
        TestData data = new TestData("test", 123);
        String json = jsonCodec.obj2str(data);
        assertTrue(json.contains("\"name\":\"test\""));
        assertTrue(json.contains("\"value\":123"));
    }

    @Test
    @DisplayName("测试对象转字节数组")
    void testObj2byte() {
        // 测试null值
        assertArrayEquals(new byte[0], jsonCodec.obj2byte(null));

        // 测试字符串
        byte[] bytes = jsonCodec.obj2byte("test");
        assertArrayEquals("test".getBytes(), bytes);

        // 测试对象
        TestData data = new TestData("test", 123);
        byte[] objBytes = jsonCodec.obj2byte(data);
        assertNotNull(objBytes);
        assertTrue(objBytes.length > 0);
    }

    @Test
    @DisplayName("测试字符串转对象")
    void testStr2obj() {
        // 测试null和空字符串
        assertNull(jsonCodec.str2obj(null, TestData.class));
        assertNull(jsonCodec.str2obj("", TestData.class));
        assertNull(jsonCodec.str2obj(" ", TestData.class));

        // 测试正常转换
        String json = "{\"name\":\"test\",\"value\":123}";
        TestData data = jsonCodec.str2obj(json, TestData.class);
        assertNotNull(data);
        assertEquals("test", data.getName());
        assertEquals(123, data.getValue());
    }

    @Test
    @DisplayName("测试字节数组转对象")
    void testByte2obj() {
        // 测试null和空数组
        assertNull(jsonCodec.byte2obj(null, new tools.jackson.core.type.TypeReference<TestData>() {
        }));
        assertNull(jsonCodec.byte2obj(new byte[0], new tools.jackson.core.type.TypeReference<TestData>() {
        }));

        // 测试正常转换
        String json = "{\"name\":\"test\",\"value\":123}";
        TestData data = jsonCodec.byte2obj(json.getBytes(), new tools.jackson.core.type.TypeReference<>() {
        });
        assertNotNull(data);
        assertEquals("test", data.getName());
        assertEquals(123, data.getValue());
    }

    @Test
    @DisplayName("parse：正常对象、数组、字面量 null、空白与非法 JSON")
    void testParse() {
        JsonNode object = jsonCodec.parse("{\"name\":\"test\",\"value\":123}");
        assertTrue(object.isObject());
        assertEquals("test", object.get("name").asString());
        assertEquals(123, object.get("value").asInt());

        JsonNode array = jsonCodec.parse("[1,2,3]");
        assertTrue(array.isArray());
        assertEquals(3, array.size());
        assertEquals(2, array.get(1).asInt());

        JsonNode nullLiteral = jsonCodec.parse("null");
        assertTrue(nullLiteral.isNull());

        assertThrows(IllegalArgumentException.class, () -> jsonCodec.parse(""));
        assertThrows(IllegalArgumentException.class, () -> jsonCodec.parse("   "));
        assertThrows(JacksonException.class, () -> jsonCodec.parse("{"));
        assertThrows(JacksonException.class, () -> jsonCodec.parse("not-json"));
    }

    @Test
    @DisplayName("测试字节数组转JsonNode")
    void testByte2node() {
        // 测试null和空数组
        assertNull(jsonCodec.byte2node(null));
        assertNull(jsonCodec.byte2node(new byte[0]));

        // 测试正常转换
        String json = "{\"name\":\"test\",\"value\":123}";
        tools.jackson.databind.JsonNode node = jsonCodec.byte2node(json.getBytes());
        assertNotNull(node);
        assertTrue(node.has("name"));
        assertTrue(node.has("value"));
        assertEquals("test", node.get("name").asString());
        assertEquals(123, node.get("value").asInt());
    }

    @Test
    @DisplayName("测试查找JsonNode")
    void testLookupNode() {
        String json = "{\"level1\":{\"level2\":{\"name\":\"test\"}}}";
        tools.jackson.databind.JsonNode node = jsonCodec.byte2node(json.getBytes());

        // 正常查找
        tools.jackson.databind.JsonNode found = jsonCodec.lookupNode(node, "level1.level2.name");
        assertNotNull(found);
        assertEquals("test", found.asString());

        // 查找不存在的路径
        tools.jackson.databind.JsonNode notFound = jsonCodec.lookupNode(node, "level1.level2.notexist");
        assertNull(notFound);

        // 查找空路径
        tools.jackson.databind.JsonNode sameNode = jsonCodec.lookupNode(node, null);
        assertEquals(node, sameNode);
    }

    @Test
    @DisplayName("测试JsonNode转文本")
    void testAsString() {
        String json = "{\"name\":\"test\"}";
        tools.jackson.databind.JsonNode node = jsonCodec.byte2node(json.getBytes());

        assertEquals("test", jsonCodec.asString(node.get("name")));
        assertNull(jsonCodec.asString(null));
    }

    @Test
    @DisplayName("测试JsonNode转基本类型")
    void testAsBasicTypes() {
        String json = "{\"bool\":true,\"int\":123,\"double\":123.45,\"long\":123456789}";
        tools.jackson.databind.JsonNode node = jsonCodec.byte2node(json.getBytes());

        assertTrue(jsonCodec.asBoolean(node.get("bool")));
        assertEquals(123, jsonCodec.asInt(node.get("int")));
        assertEquals(123.45, jsonCodec.asDouble(node.get("double")));
        assertEquals(123456789L, jsonCodec.asLong(node.get("long")));

        // 测试null值
        assertFalse(jsonCodec.asBoolean(null));
        assertEquals(0, jsonCodec.asInt(null));
        assertEquals(0.0, jsonCodec.asDouble(null));
        assertEquals(0L, jsonCodec.asLong(null));
    }

    @Test
    @DisplayName("测试对象转换")
    void testConvert() {
        // 测试null值与空白字符串
        assertNull(jsonCodec.convert(null, TestData.class));
        assertNull(jsonCodec.convert("  ", TestData.class));

        // 测试字符串按 JSON 文本解析
        TestData fromText = jsonCodec.convert("{\"name\":\"test\",\"value\":123}", TestData.class);
        assertEquals("test", fromText.getName());
        assertEquals(123, fromText.getValue());

        // 测试 Map 转对象
        TestData fromMap = jsonCodec.convert(java.util.Map.of("name", "test", "value", 123), TestData.class);
        assertEquals("test", fromMap.getName());
        assertEquals(123, fromMap.getValue());

        // 测试 JsonNode 转对象
        TestData fromNode = jsonCodec.convert(jsonCodec.str2node("{\"name\":\"test\",\"value\":123}"), TestData.class);
        assertEquals("test", fromNode.getName());
        assertEquals(123, fromNode.getValue());

        // 测试泛型类型
        java.util.List<TestData> list = jsonCodec.convert(
            java.util.List.of(java.util.Map.of("name", "a", "value", 1)),
            new tools.jackson.core.type.TypeReference<>() {
            });
        assertEquals(1, list.size());
        assertEquals("a", list.getFirst().getName());
    }

    @Test
    @DisplayName("测试含原始数字节点的对象转换")
    void testConvertRawNumber() {
        JsonCodec codec = JsonCodecBuilder.builder()
            .withConfig(builder -> builder.addModule(new NestedJsonStringModule()))
            .withDefaults().build();
        tools.jackson.databind.JsonNode node = codec.str2obj("{\"name\":\"test\",\"value\":45360}", tools.jackson.databind.JsonNode.class);

        TestData data = codec.convert(node, TestData.class);
        assertEquals(45360, data.getValue());

        Object plain = codec.convert(node, Object.class);
        assertInstanceOf(java.util.Map.class, plain);
        assertEquals(45360, ((Number) ((java.util.Map<?, ?>) plain).get("value")).intValue());

        java.util.Map<String, Object> wrapped = new java.util.HashMap<>();
        wrapped.put("name", "test");
        wrapped.put("value", node.get("value"));
        assertEquals(45360, codec.convert(wrapped, TestData.class).getValue());
    }

    @Test
    @DisplayName("select：确定路径、通配、根数组、缺失跳过、点分下标等价、空路径")
    void testSelect() {
        JsonNode root = jsonCodec.str2node("""
            {"items":[{"id":1,"sku":"a"},{"id":2},{"id":3,"sku":"c"}],"meta":{"n":9}}
            """);

        List<JsonCodec.Match> one = jsonCodec.select(root, "meta.n");
        assertEquals(1, one.size());
        assertEquals("meta.n", one.getFirst().path());
        assertEquals(9, one.getFirst().node().asInt());

        List<JsonCodec.Match> wild = jsonCodec.select(root, "items[].id");
        assertEquals(List.of("items[0].id", "items[1].id", "items[2].id"),
            wild.stream().map(JsonCodec.Match::path).toList());

        List<JsonCodec.Match> nestedWild = jsonCodec.select(root, "items[].sku");
        assertEquals(List.of("items[0].sku", "items[2].sku"),
            nestedWild.stream().map(JsonCodec.Match::path).toList());

        assertEquals(1, jsonCodec.select(root, "items.0").size());
        assertEquals(1, jsonCodec.select(root, "items[0]").size());
        assertEquals(jsonCodec.select(root, "items.0").getFirst().node(),
            jsonCodec.select(root, "items[0]").getFirst().node());

        JsonNode arrayRoot = jsonCodec.str2node("[{\"a\":1},{\"a\":2}]");
        assertEquals(List.of("[0].a", "[1].a"),
            jsonCodec.select(arrayRoot, "[].a").stream().map(JsonCodec.Match::path).toList());
        assertEquals(1, jsonCodec.select(arrayRoot, "[0].a").getFirst().node().asInt());

        assertTrue(jsonCodec.select(root, "items[].missing").isEmpty());
        assertTrue(jsonCodec.select(root, "nope").isEmpty());

        List<JsonCodec.Match> emptyPath = jsonCodec.select(root, "");
        assertEquals(1, emptyPath.size());
        assertEquals("", emptyPath.getFirst().path());
        assertEquals(root, emptyPath.getFirst().node());
    }

    @Test
    @DisplayName("removeNode：嵌套路径、通配删字段、通配删数组元素不错位")
    void testRemoveNode() {
        JsonNode root = jsonCodec.str2node("""
            {"a":{"b":1},"items":[{"id":1},{"id":2},{"id":3}]}
            """);
        assertEquals(1, jsonCodec.removeNode(root, "a.b"));
        assertNull(jsonCodec.lookupNode(root, "a.b"));
        assertTrue(root.get("a").isObject());

        assertEquals(3, jsonCodec.removeNode(root, "items[].id"));
        assertEquals(3, root.get("items").size());
        assertFalse(root.get("items").get(0).has("id"));

        JsonNode arrayHolder = jsonCodec.str2node("{\"items\":[{\"x\":1},{\"x\":2},{\"x\":3}]}");
        assertEquals(3, jsonCodec.removeNode(arrayHolder, "items[]"));
        assertEquals(0, arrayHolder.get("items").size());
    }

    @Test
    @DisplayName("walk：DFS/BFS 顺序、SKIP、STOP、深度；深层不栈溢出")
    void testWalk() {
        JsonNode root = jsonCodec.str2node("{\"a\":{\"b\":1},\"c\":[2,3]}");

        List<String> dfs = new ArrayList<>();
        jsonCodec.walk(root, JsonCodec.Order.DEPTH_FIRST, (path, node, depth) -> {
            dfs.add(path + "@" + depth);
            return JsonCodec.Visit.CONTINUE;
        });
        assertEquals(List.of("@0", "a@1", "a.b@2", "c@1", "c[0]@2", "c[1]@2"), dfs);

        List<String> bfs = new ArrayList<>();
        jsonCodec.walk(root, JsonCodec.Order.BREADTH_FIRST, (path, node, depth) -> {
            bfs.add(path + "@" + depth);
            return JsonCodec.Visit.CONTINUE;
        });
        assertEquals(List.of("@0", "a@1", "c@1", "a.b@2", "c[0]@2", "c[1]@2"), bfs);

        List<String> skipped = new ArrayList<>();
        jsonCodec.walk(root, JsonCodec.Order.DEPTH_FIRST, (path, node, depth) -> {
            skipped.add(path);
            return "a".equals(path) ? JsonCodec.Visit.SKIP : JsonCodec.Visit.CONTINUE;
        });
        assertFalse(skipped.contains("a.b"));

        List<String> stopped = new ArrayList<>();
        jsonCodec.walk(root, JsonCodec.Order.DEPTH_FIRST, (path, node, depth) -> {
            stopped.add(path);
            return "a".equals(path) ? JsonCodec.Visit.STOP : JsonCodec.Visit.CONTINUE;
        });
        assertEquals(List.of("", "a"), stopped);

        ObjectNode deep = tools.jackson.databind.node.JsonNodeFactory.instance.objectNode();
        ObjectNode cursor = deep;
        for (int i = 0; i < 10_000; i++) {
            ObjectNode next = cursor.putObject("n");
            cursor = next;
        }
        cursor.put("leaf", true);
        int[] count = {0};
        jsonCodec.walk(deep, JsonCodec.Order.DEPTH_FIRST, (path, node, depth) -> {
            count[0]++;
            return JsonCodec.Visit.CONTINUE;
        });
        assertTrue(count[0] > 10_000);
    }

    @Test
    @DisplayName("transform：叶子改写，根为叶子时可整体替换")
    void testTransform() {
        JsonNode root = jsonCodec.str2node("{\"a\":\"x\",\"b\":{\"c\":\"y\"}}");
        JsonNode transformed = jsonCodec.transform(root, leaf ->
            leaf.isString() ? jsonCodec.str2node("\"" + leaf.asString().toUpperCase() + "\"") : leaf
        );
        assertEquals("X", transformed.get("a").asString());
        assertEquals("Y", transformed.get("b").get("c").asString());

        JsonNode scalar = jsonCodec.str2node("\"hi\"");
        JsonNode replaced = jsonCodec.transform(scalar, leaf -> jsonCodec.str2node("\"bye\""));
        assertEquals("bye", replaced.asString());
    }

    @Test
    @DisplayName("sort：深层排序、原节点不变、两重载一致、数字原文保留")
    void testSort() {
        String raw = "{\"z\":1e5,\"a\":{\"y\":1.50,\"b\":123456789012345678901234567890},\"m\":[{\"d\":1,\"c\":2}]}";
        JsonNode original = jsonCodec.str2node(raw);
        String before = jsonCodec.obj2str(original);

        JsonCodec rawCodec = JsonCodecBuilder.builder()
            .withDefaults()
            .withConfig(b -> b.addModule(new NestedJsonStringModule()))
            .build();
        byte[] bytes = raw.getBytes();
        String fromBytes = rawCodec.sort(bytes);
        JsonNode tree = rawCodec.str2obj(raw, JsonNode.class);
        String snapshot = rawCodec.obj2str(tree);
        String fromNode = rawCodec.sort(tree);

        assertEquals(fromBytes, fromNode);
        assertEquals(snapshot, rawCodec.obj2str(tree));
        assertTrue(fromBytes.contains("1e5"));
        assertTrue(fromBytes.contains("1.50"));
        assertTrue(fromBytes.contains("123456789012345678901234567890"));
        assertEquals("{\"a\":{\"b\":123456789012345678901234567890,\"y\":1.50},\"m\":[{\"c\":2,\"d\":1}],\"z\":1e5}",
            fromBytes);

        assertEquals(before, jsonCodec.obj2str(original));
    }

    @Test
    @DisplayName("默认值：POJO 声明序；基本类型 null 报错")
    void testDefaultsDeclarationOrderAndNullPrimitive() {
        JsonCodec codec = JsonCodecFactory.instance();
        DeclaredOrderDto dto = new DeclaredOrderDto();
        dto.zeta = "z";
        dto.when = LocalDateTime.of(2025, 1, 2, 3, 4, 5);
        dto.mid = 1;
        dto.alpha = "a";
        assertEquals(
            "{\"zeta\":\"z\",\"when\":\"2025-01-02T03:04:05\",\"mid\":1,\"alpha\":\"a\"}",
            codec.obj2str(dto)
        );
        assertThrows(MismatchedInputException.class,
            () -> codec.str2obj("{\"mid\":null}", DeclaredOrderDto.class));
    }

    @Test
    @DisplayName("路径静态方法 head/leaf/child/index")
    void testPathHelpers() {
        assertEquals("items", JsonCodec.head("items[0].id"));
        assertEquals("", JsonCodec.head("[0].a"));
        assertEquals("", JsonCodec.head(null));
        assertEquals("sku", JsonCodec.leaf("items[].sku"));
        assertEquals("tags", JsonCodec.leaf("a.tags[0]"));
        assertEquals("name", JsonCodec.leaf("buyer.name"));
        assertEquals("", JsonCodec.leaf(null));
        assertEquals("k", JsonCodec.child("", "k"));
        assertEquals("a.b", JsonCodec.child("a", "b"));
        assertEquals("items[0]", JsonCodec.index("items", 0));
        assertEquals("[0]", JsonCodec.index("", 0));
        assertEquals(JsonCodec.WILDCARD, "[]");
    }

    @Test
    @DisplayName("路径缓存超过上限后仍正确")
    void testPathCacheEviction() {
        JsonCodec codec = JsonCodecBuilder.builder().withDefaults().pathCacheSize(2).build();
        JsonNode root = codec.str2node("{\"a\":1,\"b\":2,\"c\":3,\"d\":4}");
        assertEquals(1, codec.lookupNode(root, "a").asInt());
        assertEquals(2, codec.lookupNode(root, "b").asInt());
        assertEquals(3, codec.lookupNode(root, "c").asInt());
        assertEquals(4, codec.lookupNode(root, "d").asInt());
        assertEquals(1, codec.lookupNode(root, "a").asInt());
    }

    // 测试用的内部类
    public static class TestData {
        private String name;
        private int value;

        public TestData() {
        }

        public TestData(String name, int value) {
            this.name = name;
            this.value = value;
        }

        public String getName() {
            return name;
        }

        public int getValue() {
            return value;
        }
    }

    public static class DeclaredOrderDto {
        public String zeta;
        public LocalDateTime when;
        public int mid;
        public String alpha;
    }
}
