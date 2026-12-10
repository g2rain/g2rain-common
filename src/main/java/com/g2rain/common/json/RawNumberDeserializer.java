package com.g2rain.common.json;


import com.g2rain.common.exception.BusinessException;
import com.g2rain.common.exception.SystemErrorCode;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.deser.std.StdDeserializer;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.BooleanNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.NullNode;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.node.StringNode;

import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Deque;
import java.util.Objects;

/**
 * Jackson 自定义反序列化器：将 JSON 读成 {@link JsonNode}，数字保留原文为 {@link RawNumberNode}。
 * <p>
 * 对象与数组用显式栈展开，避免深嵌套递归栈溢出。字符串节点经 {@link #string(String, DeserializationContext)}
 * 生成，子类可覆盖以实现嵌套 JSON 字符串展开。
 * </p>
 *
 * @author alpha
 * @since 2025/10/5
 */
public class RawNumberDeserializer extends StdDeserializer<JsonNode> {

    /**
     * 默认构造：目标类型 {@link JsonNode}。
     */
    public RawNumberDeserializer() {
        super(JsonNode.class);
    }

    /**
     * 按当前 token 读出一个完整值；容器用栈迭代构建。
     *
     * @param parser  JSON 解析器
     * @param context 反序列化上下文（供 {@link #string} 及子类使用）
     * @return 反序列化后的节点；无内容时可能为 {@code null}
     * @throws BusinessException 遇到不可用 token 或无法识别的 token
     */
    @Override
    public @Nullable JsonNode deserialize(JsonParser parser, DeserializationContext context) {
        // 首 token 未就绪时先推进
        JsonToken token = parser.currentToken();
        if (Objects.isNull(token)) {
            token = parser.nextToken();
        }

        Deque<Frame> stack = new ArrayDeque<>();
        JsonNode root = null;

        while (Objects.nonNull(token)) {
            switch (token) {
                case START_OBJECT -> {
                    // 新建对象：若已有父容器则先挂上，再入栈继续填字段
                    ObjectNode object = JsonNodeFactory.instance.objectNode();
                    attachToParent(stack, object);
                    if (Objects.isNull(root)) {
                        root = object;
                    }
                    stack.push(Frame.object(object));
                }
                case START_ARRAY -> {
                    // 新建数组：同样先挂父再入栈
                    ArrayNode array = JsonNodeFactory.instance.arrayNode();
                    attachToParent(stack, array);
                    if (Objects.isNull(root)) {
                        root = array;
                    }
                    stack.push(Frame.array(array));
                }
                case PROPERTY_NAME -> {
                    // 记下字段名，等下一 value token 写入
                    Frame frame = stack.peek();
                    if (Objects.nonNull(frame)) {
                        frame.fieldName = parser.currentName();
                    }
                }
                case END_OBJECT, END_ARRAY -> {
                    // 容器结束；栈空说明整棵树读完
                    stack.pop();
                    if (stack.isEmpty()) {
                        return root;
                    }
                }
                case VALUE_NUMBER_INT, VALUE_NUMBER_FLOAT -> {
                    // 数字一律走 RawNumberNode，保留原文（含 1e5、1.50）
                    JsonNode number = new RawNumberNode(parser.getValueAsString());
                    if (stack.isEmpty()) {
                        return number;
                    }
                    attach(Objects.requireNonNull(stack.peek()), number);
                }
                case VALUE_STRING -> {
                    // 字符串统一经 string(...)，子类可展开嵌套 JSON
                    JsonNode string = string(parser.getValueAsString(), context);
                    if (stack.isEmpty()) {
                        return string;
                    }
                    attach(Objects.requireNonNull(stack.peek()), string);
                }
                case VALUE_TRUE -> {
                    if (stack.isEmpty()) {
                        return BooleanNode.TRUE;
                    }
                    attach(Objects.requireNonNull(stack.peek()), BooleanNode.TRUE);
                }
                case VALUE_FALSE -> {
                    if (stack.isEmpty()) {
                        return BooleanNode.FALSE;
                    }
                    attach(Objects.requireNonNull(stack.peek()), BooleanNode.FALSE);
                }
                case VALUE_NULL -> {
                    if (stack.isEmpty()) {
                        return NullNode.instance;
                    }
                    attach(Objects.requireNonNull(stack.peek()), NullNode.instance);
                }
                case VALUE_EMBEDDED_OBJECT -> {
                    JsonNode embedded = embeddedNode(parser.getEmbeddedObject());
                    if (stack.isEmpty()) {
                        return embedded;
                    }
                    attach(Objects.requireNonNull(stack.peek()), embedded);
                }
                case NOT_AVAILABLE -> throw new BusinessException(SystemErrorCode.DESERIALIZER_NOT_AVAILABLE);
                default -> throw new BusinessException(SystemErrorCode.JSON_SERIALIZER_ERROR);
            }

            token = parser.nextToken();
        }

        return root;
    }

    /**
     * 将字符串 token 转为节点；默认包装为 {@link StringNode}。
     * <p>子类可覆盖以展开形似 JSON 对象/数组的字符串。
     *
     * @param value   字符串原文
     * @param context 反序列化上下文
     * @return 对应节点
     */
    protected JsonNode string(String value, DeserializationContext context) {
        return StringNode.valueOf(value);
    }

    /**
     * 栈非空时把节点挂到当前容器。
     *
     * @param stack 容器栈
     * @param node  待挂载的子节点
     */
    private static void attachToParent(Deque<Frame> stack, JsonNode node) {
        if (!stack.isEmpty()) {
            attach(Objects.requireNonNull(stack.peek()), node);
        }
    }

    /**
     * 把子节点写入栈顶对象或数组。
     *
     * @param frame 栈顶帧
     * @param child 子节点
     */
    private static void attach(Frame frame, JsonNode child) {
        ObjectNode object = frame.object;
        if (Objects.nonNull(object)) {
            object.set(Objects.requireNonNull(frame.fieldName, "fieldName"), child);
            frame.fieldName = null;
            return;
        }
        Objects.requireNonNull(frame.array, "array").add(child);
    }

    /**
     * 嵌入对象转为字符串节点；{@code byte[]} 走 Base64。
     *
     * @param embedded 嵌入对象；可为 {@code null}
     * @return 对应节点
     */
    private static JsonNode embeddedNode(@Nullable Object embedded) {
        if (Objects.isNull(embedded)) {
            return NullNode.instance;
        }
        if (embedded instanceof byte[] bytes) {
            return StringNode.valueOf(Base64.getEncoder().encodeToString(bytes));
        }
        return StringNode.valueOf(String.valueOf(embedded));
    }

    /**
     * 栈帧：正在构建的对象或数组，以及对象上待写入的字段名。
     *
     * @author alpha
     * @since 2026/12/9
     */
    private static final class Frame {
        /**
         * 正在构建的对象；数组帧时为 {@code null}。
         */
        private final @Nullable ObjectNode object;
        /**
         * 正在构建的数组；对象帧时为 {@code null}。
         */
        private final @Nullable ArrayNode array;
        /**
         * 对象帧上待写入的字段名。
         */
        private @Nullable String fieldName;

        /**
         * 构造栈帧。
         *
         * @param object 对象节点；数组帧传 {@code null}
         * @param array  数组节点；对象帧传 {@code null}
         */
        private Frame(@Nullable ObjectNode object, @Nullable ArrayNode array) {
            this.object = object;
            this.array = array;
        }

        /**
         * 创建对象帧。
         *
         * @param object 对象节点
         * @return 栈帧
         */
        private static Frame object(ObjectNode object) {
            return new Frame(object, null);
        }

        /**
         * 创建数组帧。
         *
         * @param array 数组节点
         * @return 栈帧
         */
        private static Frame array(ArrayNode array) {
            return new Frame(null, array);
        }
    }
}
