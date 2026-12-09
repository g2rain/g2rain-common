package com.g2rain.common.json;


import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.StringNode;

import java.util.Objects;

/**
 * {@link JsonNode} 反序列化增强：字符串 token 形似 JSON 对象/数组时展开为子树，否则为 {@link StringNode}。
 *
 * <p>供 {@code str2obj(..., JsonNode.class)} 使用；{@link Object} 路径见 {@link NestedJsonStrObjectDeserializer}。
 * 解析失败时退回原字符串节点。非字符串 token 走父类 {@link RawNumberDeserializer} 的显式栈逻辑。
 *
 * @author alpha
 * @since 2026/12/9
 */
public class NestedJsonStrNodeDeserializer extends RawNumberDeserializer {

    /**
     * 字符串 token 尝试二次解析为 JSON 子树；普通文本保持 {@link StringNode}。
     *
     * @param value   字符串原文
     * @param context 反序列化上下文
     * @return 展开后的子树或原字符串节点
     */
    @Override
    protected JsonNode string(String value, DeserializationContext context) {
        // 非 JSON 对象/数组形态的字符串，包装为 StringNode
        if (NestedJsonStringSupport.isPlainString(value)) {
            return StringNode.valueOf(value);
        }

        try {
            // 子 parser + 同一 context，内层字符串 JSON 继续走 JsonNode 路径（含再嵌套字符串）
            try (JsonParser nested = context.createParser(value.trim())) {
                return Objects.requireNonNull(context.readValue(nested, JsonNode.class));
            }
        } catch (JacksonException ignored) {
            // 解析失败：保留原字符串节点
            return StringNode.valueOf(value);
        }
    }
}
