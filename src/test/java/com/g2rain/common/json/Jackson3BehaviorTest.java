package com.g2rain.common.json;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.core.StreamWriteFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.cfg.JsonNodeFeature;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * J1：Jackson 3 行为验证；J2 后与评审决定对齐的断言已更新。
 */
@DisplayName("Jackson 3 行为验证")
class Jackson3BehaviorTest {

    /**
     * 字段按非字母顺序声明，覆盖 LocalDateTime / Date / int。
     */
    static final class SampleDto {
        public String zeta;
        public LocalDateTime when;
        public Date epoch;
        public int mid;
        public String alpha;

        SampleDto() {
        }

        SampleDto(String zeta, LocalDateTime when, Date epoch, int mid, String alpha) {
            this.zeta = zeta;
            this.when = when;
            this.epoch = epoch;
            this.mid = mid;
            this.alpha = alpha;
        }
    }

    /**
     * 观察结果（J2 评审后）：
     * <ul>
     *     <li>字段按声明顺序：zeta → when → epoch → mid → alpha
     *     （{@code withDefaults} 关闭 {@code SORT_PROPERTIES_ALPHABETICALLY}）。</li>
     *     <li>{@code LocalDateTime} 输出 ISO 本地形式。</li>
     *     <li>{@code Date} 不再配 {@code defaultDateFormat}，输出 ISO-8601 UTC。</li>
     *     <li>JSON 中 {@code int} 为 {@code null} 时抛 {@link MismatchedInputException}。</li>
     * </ul>
     */
    @Test
    @DisplayName("1. JsonCodecFactory.instance() 默认值：字段序 / 日期格式 / null→int")
    void defaultsOfJsonCodecFactory() {
        JsonCodec codec = JsonCodecFactory.instance();
        LocalDateTime when = LocalDateTime.of(2025, 9, 26, 15, 30, 45);
        Date epoch = Date.from(when.atZone(java.time.ZoneId.systemDefault()).toInstant());
        SampleDto dto = new SampleDto("z", when, epoch, 7, "a");

        String json = codec.obj2str(dto);
        // Date 走默认时区的 ISO-8601（不再使用 SimpleDateFormat）
        assertTrue(json.startsWith("{\"zeta\":\"z\",\"when\":\"2025-09-26T15:30:45\",\"epoch\":\""));
        assertTrue(json.endsWith("\",\"mid\":7,\"alpha\":\"a\"}"));
        assertTrue(json.contains("T") && (json.contains("Z") || json.contains("+") || json.contains("-08") || json.contains("+08")));

        MismatchedInputException ex = assertThrows(
            MismatchedInputException.class,
            () -> codec.str2obj("{\"mid\":null,\"zeta\":\"z\",\"alpha\":\"a\"}", SampleDto.class)
        );
        assertTrue(ex.getMessage().contains("FAIL_ON_NULL_FOR_PRIMITIVES"));
    }

    /**
     * 观察结果（在 {@code withDefaults} 上关闭 {@code STRIP_TRAILING_BIGDECIMAL_ZEROES}、
     * 开启 {@code WRITE_BIGDECIMAL_AS_PLAIN}，且不注册 {@code RawNumberDeserializer}）：
     * <ul>
     *     <li>整数、长整数、超长整数、普通小数（含尾随零如 {@code 1.50}/{@code 1.5000}）、
     *     负数、{@code 0.000001} 读树再写回与原文一致。</li>
     *     <li>科学计数法不一致：{@code 1e5}/{@code 1E5}/{@code 1.0e5} → {@code 100000}。</li>
     * </ul>
     */
    @Test
    @DisplayName("3. 不用 RawNumberNode：数字读树写回")
    void numberRoundTripWithoutRawNumberNode() {
        JsonMapper mapper = JsonCodecBuilder.builder()
            .withDefaults()
            .withConfig(builder -> {
                builder.disable(JsonNodeFeature.STRIP_TRAILING_BIGDECIMAL_ZEROES);
                builder.enable(StreamWriteFeature.WRITE_BIGDECIMAL_AS_PLAIN);
            })
            .build()
            .jsonMapper;

        Map<String, String> expectedByInput = new LinkedHashMap<>();
        expectedByInput.put("0", "0");
        expectedByInput.put("1", "1");
        expectedByInput.put("42", "42");
        expectedByInput.put("45360", "45360");
        expectedByInput.put("9223372036854775807", "9223372036854775807");
        expectedByInput.put("-1", "-1");
        expectedByInput.put("-42", "-42");
        expectedByInput.put("-9223372036854775808", "-9223372036854775808");
        expectedByInput.put("123456789012345678901234567890", "123456789012345678901234567890");
        expectedByInput.put("1.50", "1.50");
        expectedByInput.put("123.45", "123.45");
        expectedByInput.put("12345.6789", "12345.6789");
        expectedByInput.put("1e5", "100000");
        expectedByInput.put("1E5", "100000");
        expectedByInput.put("1.0e5", "100000");
        expectedByInput.put("0.000001", "0.000001");
        expectedByInput.put("-0.000001", "-0.000001");
        expectedByInput.put("-1.50", "-1.50");
        expectedByInput.put("1.0", "1.0");
        expectedByInput.put("10.0", "10.0");
        expectedByInput.put("1.5000", "1.5000");

        List<String> mismatches = new ArrayList<>();
        for (Map.Entry<String, String> entry : expectedByInput.entrySet()) {
            String input = entry.getKey();
            String expected = entry.getValue();
            String asToken = mapper.writeValueAsString(mapper.readTree(input));
            String asField = mapper.writeValueAsString(mapper.readTree("{\"v\":" + input + "}"));
            assertEquals(expected, asToken, "token round-trip for " + input);
            assertEquals("{\"v\":" + expected + "}", asField, "field round-trip for " + input);
            if (!input.equals(asToken)) {
                mismatches.add(input + " → " + asToken);
            }
        }

        assertEquals(List.of("1e5 → 100000", "1E5 → 100000", "1.0e5 → 100000"), mismatches);
    }

    /**
     * 观察结果：开启 {@code JsonNodeFeature.WRITE_PROPERTIES_SORTED} 后，
     * 对象各层（含数组内对象）写回均按键名字典序；输出与 {@link JsonCodec#sort(byte[])} 完全相同。
     */
    @Test
    @DisplayName("4. WRITE_PROPERTIES_SORTED 深层按键排序")
    void writePropertiesSortedIsDeep() {
        String nested = "{\"z\":1,\"a\":{\"y\":2,\"b\":3,\"m\":[{\"d\":4,\"c\":5},{\"b\":6,\"a\":7}]},\"m\":8}";
        String expectedSorted = "{\"a\":{\"b\":3,\"m\":[{\"c\":5,\"d\":4},{\"a\":7,\"b\":6}],\"y\":2},\"m\":8,\"z\":1}";

        JsonMapper sortedMapper = JsonCodecBuilder.builder()
            .withDefaults()
            .withConfig(builder -> builder.enable(JsonNodeFeature.WRITE_PROPERTIES_SORTED))
            .build()
            .jsonMapper;

        JsonNode tree = sortedMapper.readTree(nested);
        String featureOut = sortedMapper.writeValueAsString(tree);
        assertEquals(expectedSorted, featureOut);
        assertKeysSortedDeep(sortedMapper.readTree(featureOut));

        String codecSort = JsonCodecFactory.instance().sort(nested.getBytes());
        assertEquals(expectedSorted, codecSort);
        assertEquals(codecSort, featureOut);
    }

    private static void assertKeysSortedDeep(JsonNode node) {
        if (node instanceof ObjectNode object) {
            List<String> keys = new ArrayList<>();
            Iterator<String> names = object.propertyNames().iterator();
            while (names.hasNext()) {
                keys.add(names.next());
            }
            List<String> sorted = new ArrayList<>(keys);
            sorted.sort(String::compareTo);
            assertEquals(sorted, keys, "object keys should be sorted: " + keys);
            for (JsonNode child : object) {
                assertKeysSortedDeep(child);
            }
            return;
        }
        if (node instanceof ArrayNode array) {
            for (JsonNode child : array) {
                assertKeysSortedDeep(child);
            }
        }
    }
}
