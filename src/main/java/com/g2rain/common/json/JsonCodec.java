package com.g2rain.common.json;


import com.g2rain.common.exception.BusinessException;
import com.g2rain.common.utils.Collections;
import com.g2rain.common.utils.Constants;
import com.g2rain.common.utils.Strings;
import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.cfg.JsonNodeFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.UnaryOperator;

/**
 * 基于 Jackson {@link JsonMapper} 的 JSON 编解码与树操作。
 *
 * <h2>路径写法</h2>
 * <ul>
 *     <li>段用 {@code .} 分隔；{@code [n]} 为数组下标；{@code []} 为通配（数组每一项）。</li>
 *     <li>根是数组时可写 {@code [0].a}、{@code [].a}。</li>
 *     <li>纯数字的点分段遇到数组节点按下标处理（{@code items.0} 与 {@code items[0]} 等价）。</li>
 *     <li>键中含 {@code .}、{@code [}、{@code ]} 不支持。</li>
 *     <li>缺失规则：确定路径（无通配）缺失即无结果；通配路径下某项缺失直接跳过，不报错。</li>
 * </ul>
 *
 * @author alpha
 * @since 2025/10/5
 */
public class JsonCodec {

    /**
     * 路径段分隔符。
     */
    private static final char PATH_DOT = '.';

    /**
     * 下标或通配的左括号。
     */
    private static final char PATH_BRACKET_OPEN = '[';

    /**
     * 下标或通配的右括号。
     */
    private static final char PATH_BRACKET_CLOSE = ']';

    /**
     * 数组通配常量，字面量为 {@code []}。
     */
    public static final String WILDCARD = "[]";

    /**
     * 排序用模块名。
     */
    private static final String SORT_RAW_NUMBER_MODULE = "sort-raw-number";

    /**
     * Jackson JSON 处理对象。
     */
    final JsonMapper jsonMapper;

    /**
     * 排序专用 mapper：注册 {@link RawNumberDeserializer}，开启 {@link JsonNodeFeature#WRITE_PROPERTIES_SORTED}。
     */
    private final JsonMapper sortMapper;

    /**
     * 路径编译缓存上限。
     */
    private final int pathCacheSize;

    /**
     * 路径编译缓存（访问序 + 锁）；超出淘汰最久未用。
     */
    private final LinkedHashMap<String, List<Segment>> pathCache;

    /**
     * 路径缓存锁。
     */
    private final Object pathCacheLock = new Object();

    /**
     * 使用默认路径缓存上限构造。
     *
     * @param jsonMapper Jackson {@link JsonMapper} 实例
     */
    JsonCodec(JsonMapper jsonMapper) {
        this(jsonMapper, JsonCodecBuilder.DEFAULT_PATH_CACHE_SIZE);
    }

    /**
     * 构造 {@code JsonCodec}。
     *
     * @param jsonMapper    Jackson {@link JsonMapper} 实例
     * @param pathCacheSize 路径编译缓存上限（由 builder 保证 ≥ 1）
     */
    JsonCodec(JsonMapper jsonMapper, int pathCacheSize) {
        this.jsonMapper = jsonMapper;
        this.pathCacheSize = pathCacheSize;
        this.pathCache = new LinkedHashMap<>(16, 0.75f, true);
        // 排序专用：RawNumber 保数字原文 + WRITE_PROPERTIES_SORTED 深层按键排序
        this.sortMapper = jsonMapper.rebuild()
            .enable(JsonNodeFeature.WRITE_PROPERTIES_SORTED)
            .addModule(new SimpleModule(SORT_RAW_NUMBER_MODULE).addDeserializer(JsonNode.class, new RawNumberDeserializer()))
            .build();
    }

    /**
     * 将对象转换为 JSON 字符串。
     *
     * @param obj 待序列化对象
     * @param <T> 对象类型
     * @return JSON 字符串，输入为 {@code null} 返回 {@code null}
     * @throws BusinessException 序列化失败时抛出
     */
    @Contract("null -> null; !null -> !null")
    public <T> @Nullable String obj2str(@Nullable T obj) {
        if (Objects.isNull(obj)) {
            return null;
        }

        if (obj instanceof String str) {
            return str;
        }

        return jsonMapper.writeValueAsString(obj);
    }

    /**
     * 将对象转换为 JSON 字节数组。
     *
     * @param obj 待序列化对象
     * @param <T> 对象类型
     * @return JSON 字节数组，输入为 {@code null} 返回空字节数组
     * @throws BusinessException 序列化失败时抛出
     */
    public <T> byte[] obj2byte(@Nullable T obj) {
        if (Objects.isNull(obj)) {
            return Constants.EMPTY_BYTE;
        }

        if (obj instanceof String str) {
            return str.getBytes(StandardCharsets.UTF_8);
        }

        return jsonMapper.writeValueAsBytes(obj);
    }

    /**
     * 将任意对象转换为 {@link Map}。
     *
     * @param <T> 待转换对象的类型
     * @param obj 待转换的对象
     * @return 对象属性与值组成的 {@link Map}；{@code obj} 为 {@code null} 时返回 {@code null}
     */
    @Contract("null -> null; !null -> !null")
    public <T> @Nullable Map<String, Object> obj2map(@Nullable T obj) {
        if (Objects.isNull(obj)) {
            return null;
        }

        return jsonMapper.convertValue(obj, new TypeReference<>() {
        });
    }

    /**
     * 将 Java 对象转为 {@link JsonNode} 树。
     *
     * @param obj 待转换对象；已是 {@link JsonNode} 时原样返回
     * @return 对应 JSON 树；{@code null} 输入返回 {@code null}
     */
    @Contract("null -> null; !null -> !null")
    public @Nullable JsonNode obj2node(@Nullable Object obj) {
        if (Objects.isNull(obj)) {
            return null;
        }

        if (obj instanceof JsonNode node) {
            return node;
        }

        return jsonMapper.valueToTree(obj);
    }

    /**
     * 将对象转换为指定类型，效果等同 {@code str2obj(obj2str(obj), type)}，但不经字符串往返。
     * <ul>
     *     <li>{@code String}：视为 JSON 文本解析，委托 {@link #str2obj(String, Class, Class[])}；</li>
     *     <li>{@link JsonNode}：按树读取（{@code treeToValue}）；</li>
     *     <li>其他对象：{@code convertValue}。</li>
     * </ul>
     *
     * @param obj  待转换对象
     * @param type 目标类型
     * @param <T>  目标类型
     * @return 转换结果；{@code obj} 为 {@code null} 或空白字符串时返回 {@code null}
     * @throws BusinessException 转换失败时抛出
     */
    public <T> @Nullable T convert(@Nullable Object obj, Class<T> type) {
        if (Objects.isNull(obj)) {
            return null;
        }

        if (obj instanceof String str) {
            return str2obj(str, type);
        }

        if (obj instanceof JsonNode node) {
            return jsonMapper.treeToValue(node, type);
        }

        return jsonMapper.convertValue(obj, type);
    }

    /**
     * 将对象转换为指定泛型类型，规则同 {@link #convert(Object, Class)}。
     *
     * @param obj     待转换对象
     * @param typeRef 目标类型
     * @param <T>     目标类型
     * @return 转换结果；{@code obj} 为 {@code null} 或空白字符串时返回 {@code null}
     * @throws BusinessException 转换失败时抛出
     */
    public <T> @Nullable T convert(@Nullable Object obj, TypeReference<T> typeRef) {
        if (Objects.isNull(obj)) {
            return null;
        }

        if (obj instanceof String str) {
            return str2obj(str, typeRef);
        }

        if (obj instanceof JsonNode node) {
            return jsonMapper.treeToValue(node, typeRef);
        }

        return jsonMapper.convertValue(obj, typeRef);
    }

    /**
     * 将 JSON 字符串反序列化为对象。
     *
     * @param str      JSON 字符串
     * @param rawClass 原始类
     * @param typeArgs 泛型类型参数
     * @param <T>      对象类型
     * @return 反序列化对象，输入为空字符串返回 {@code null}
     * @throws BusinessException 反序列化失败时抛出
     */
    public <T> @Nullable T str2obj(@Nullable String str, Class<?> rawClass, Class<?>... typeArgs) {
        if (Strings.isBlank(str)) {
            return null;
        }

        JavaType type = jsonMapper.getTypeFactory().constructParametricType(rawClass, typeArgs);
        return jsonMapper.readValue(str, type);
    }

    /**
     * 将 JSON 字符串反序列化为指定类型。
     *
     * @param str     JSON 字符串
     * @param typeRef 目标类型
     * @param <T>     反序列化结果类型
     * @return 反序列化对象；{@code str} 为 blank 时返回 {@code null}
     * @throws BusinessException 反序列化失败时抛出
     */
    public <T> @Nullable T str2obj(@Nullable String str, TypeReference<T> typeRef) {
        if (Strings.isBlank(str)) {
            return null;
        }

        return jsonMapper.readValue(str, typeRef);
    }

    /**
     * 将 JSON 对象字符串反序列化为 {@code Map<String, Object>}。
     *
     * @param str JSON 对象字符串
     * @return 键值 Map；blank 时返回 {@code null}
     * @throws BusinessException 非法 JSON 或根节点非对象时抛出
     */
    public @Nullable Map<String, Object> str2map(@Nullable String str) {
        if (Strings.isBlank(str)) {
            return null;
        }

        return str2obj(str, new TypeReference<>() {
        });
    }

    /**
     * 将 JSON 字符串解析为 {@link JsonNode} 树。
     *
     * <p>给「可能是空白、空白就当没有」的场景；空白返回 {@code null}。
     * 调用方已确认有内容时用 {@link #parse(String)}。</p>
     *
     * @param str JSON 字符串
     * @return 根节点；blank 时返回 {@code null}
     */
    public @Nullable JsonNode str2node(@Nullable String str) {
        if (Strings.isBlank(str)) {
            return null;
        }

        return jsonMapper.readTree(str);
    }

    /**
     * 把已经确认有内容的 JSON 文本读成树；返回值非空。
     *
     * <p>与 {@link #str2node(String)} 的分工：{@code str2node} 给「可能是空白、空白就当没有」的场景，
     * 返回可空；本方法给「调用方已经确认有内容」的场景，返回非空。入参空白抛
     * {@link IllegalArgumentException}；JSON 非法时抛出 Jackson 的 {@code JacksonException}，不捕获。
     * 字面量 {@code null} 返回 {@link tools.jackson.databind.node.NullNode}。</p>
     *
     * @param json 非空白的 JSON 文本
     * @return 根节点（非空）
     * @throws IllegalArgumentException {@code json} 为空白时
     */
    public JsonNode parse(String json) {
        if (Strings.isBlank(json)) {
            throw new IllegalArgumentException("json is blank");
        }

        return jsonMapper.readTree(json);
    }

    /**
     * 将 JSON 字节数组反序列化为对象。
     *
     * @param bytes   JSON 字节数组
     * @param typeRef 类型引用
     * @param <T>     对象类型
     * @return 反序列化对象，输入为空返回 {@code null}
     * @throws BusinessException 反序列化失败时抛出
     */
    public <T> @Nullable T byte2obj(byte @Nullable [] bytes, TypeReference<T> typeRef) {
        if (Collections.isEmpty(bytes)) {
            return null;
        }

        return jsonMapper.readValue(bytes, typeRef);
    }

    /**
     * 将 JSON 字节数组反序列化为 {@link JsonNode}。
     *
     * @param bytes JSON 字节数组
     * @return {@link JsonNode} 节点，输入为空返回 {@code null}
     * @throws BusinessException 反序列化失败时抛出
     */
    public @Nullable JsonNode byte2node(byte @Nullable [] bytes) {
        if (Collections.isEmpty(bytes)) {
            return null;
        }

        return jsonMapper.readTree(bytes);
    }

    /**
     * 多值命中，按文档顺序。
     * <p>空路径（blank）返回根本身，路径为空串；无命中返回空列表。
     *
     * @param root JSON 树根
     * @param path 点分路径；可空
     * @return 命中列表；{@code root} 为 {@code null} 时为空列表
     */
    public List<Match> select(@Nullable JsonNode root, @Nullable String path) {
        if (Objects.isNull(root)) {
            return List.of();
        }
        if (Strings.isBlank(path)) {
            return List.of(new Match("", root));
        }

        List<Hit> hits = traverse(root, compile(path));
        List<Match> matches = new ArrayList<>(hits.size());
        for (Hit hit : hits) {
            matches.add(new Match(hit.path(), hit.value()));
        }
        return matches;
    }

    /**
     * 按路径读取节点；取 {@link #select} 的第一个命中。
     *
     * @param node JSON 树根
     * @param path 点分路径；blank 时原样返回 {@code node}
     * @return 命中节点；不存在时返回 {@code null}
     */
    public @Nullable JsonNode lookupNode(@Nullable JsonNode node, @Nullable String path) {
        List<Match> matches = select(node, path);
        return matches.isEmpty() ? null : matches.getFirst().node();
    }

    /**
     * 按点分路径 upsert 叶子，等价于 {@link #upsertNode(JsonNode, String, JsonNode, boolean) upsertNode(..., false)}。
     */
    public boolean upsertNode(@Nullable JsonNode node, @Nullable String path, @Nullable JsonNode value) {
        return upsertNode(node, path, value, false);
    }

    /**
     * 按点分路径 upsert 叶子，可选自动补中间路径。
     * <p>路径含通配时返回 {@code false}。{@code value} 为 Java {@code null} 时写入 JSON null。
     *
     * @param node          可变的 JSON 树根
     * @param path          点分路径
     * @param value         待写入节点
     * @param createMissing 是否自动补中间 object/array 并扩数组
     * @return 写入成功 {@code true}，否则 {@code false}
     */
    public boolean upsertNode(@Nullable JsonNode node, @Nullable String path, @Nullable JsonNode value,
                              boolean createMissing) {
        if (Objects.isNull(node) || Strings.isBlank(path)) {
            return false;
        }

        List<Segment> segments = compile(path);
        int segmentCount = segments.size();
        for (Segment segment : segments) {
            if (segment.kind() == SegmentKind.WILDCARD) {
                return false;
            }
        }

        // 逐段下钻到叶子的父节点；中间缺失时按 createMissing 决定是否补容器
        JsonNode current = node;
        for (int i = 0, j = segmentCount - 1; i < j; i++) {
            Segment part = segments.get(i);
            Segment next = segments.get(i + 1);

            if (current.isObject()) {
                ObjectNode obj = (ObjectNode) current;
                String key = propertyKey(part);
                if (Objects.isNull(key)) {
                    return false;
                }
                JsonNode child = obj.get(key);
                // 子节点缺失或类型与下一段不匹配 → 按需新建 object/array
                if (invalidNode(child, next)) {
                    if (!createMissing) {
                        return false;
                    }
                    child = expectsArray(next) ? obj.arrayNode() : obj.objectNode();
                    obj.set(key, child);
                }
                current = child;
            } else if (current.isArray()) {
                ArrayNode arr = (ArrayNode) current;
                Integer index = arrayIndex(part);
                if (Objects.isNull(index)) {
                    return false;
                }
                // 下标越界：不自动补则失败，否则扩容后再取
                if (index >= arr.size()) {
                    if (!createMissing) {
                        return false;
                    }
                    ensureArraySize(arr, index);
                }
                JsonNode child = arr.get(index);
                if (invalidNode(child, next)) {
                    if (!createMissing) {
                        return false;
                    }
                    child = expectsArray(next) ? arr.arrayNode() : arr.objectNode();
                    arr.set(index, child);
                }
                current = child;
            } else {
                return false;
            }
        }

        // 写入叶子：value 为 Java null 时写成 JSON null
        Segment leaf = segments.get(segmentCount - 1);
        JsonNode toWrite = Objects.isNull(value) ? jsonMapper.nullNode() : value;

        if (current.isObject()) {
            String key = propertyKey(leaf);
            if (Objects.isNull(key)) {
                return false;
            }
            ((ObjectNode) current).set(key, toWrite);
            return true;
        }

        if (current.isArray()) {
            ArrayNode arr = (ArrayNode) current;
            Integer index = arrayIndex(leaf);
            if (Objects.isNull(index)) {
                return false;
            }
            if (index >= arr.size()) {
                if (!createMissing) {
                    return false;
                }
                ensureArraySize(arr, index);
            }
            arr.set(index, toWrite);
            return true;
        }

        return false;
    }

    /**
     * 删除全部命中，返回删除个数；同一数组内按下标从大到小删。
     *
     * @param root JSON 树根
     * @param path 点分路径
     * @return 删除个数；根或路径无效时为 0
     */
    public int removeNode(@Nullable JsonNode root, @Nullable String path) {
        if (Objects.isNull(root) || Strings.isBlank(path)) {
            return 0;
        }

        // 先收集全部命中，再统一删除，避免边删边遍历错位
        List<Hit> hits = traverse(root, compile(path));
        if (hits.isEmpty()) {
            return 0;
        }

        // 同一数组内先删大下标，避免前移错位；不同父节点互不影响
        hits.sort(Comparator.comparingInt(Hit::index).reversed());

        int removed = 0;
        for (Hit hit : hits) {
            JsonNode parent = hit.parent();
            if (Objects.isNull(parent)) {
                continue;
            }
            String key = hit.key();
            if (parent.isObject() && Objects.nonNull(key)) {
                ((ObjectNode) parent).remove(key);
                removed++;
            } else if (parent.isArray() && hit.index() >= 0) {
                ((ArrayNode) parent).remove(hit.index());
                removed++;
            }
        }
        return removed;
    }

    /**
     * 遍历整棵树；容器与叶子都访问，先访问容器再访问其子节点。
     *
     * @param root    树根；{@code null} 时不访问
     * @param order   深度优先或广度优先
     * @param visitor 访问回调；根路径为空串、深度为 0
     */
    public void walk(@Nullable JsonNode root, Order order, Visitor visitor) {
        if (Objects.isNull(root)) {
            return;
        }

        if (order == Order.BREADTH_FIRST) {
            walkBreadthFirst(root, visitor);
            return;
        }
        walkDepthFirst(root, visitor);
    }

    /**
     * 原地改写叶子节点；显式栈遍历，不经路径缓存与 {@link #upsertNode}。
     * <p>容器只展开子节点；叶子交给 {@code leafHandler} 后写回父节点。根本身是叶子时返回处理后的值。
     *
     * @param root        待改写树根
     * @param leafHandler 叶子变换
     * @return 改写后的根；根为叶子且被替换时返回新节点；{@code root} 为 {@code null} 时返回 {@code null}
     */
    public @Nullable JsonNode transform(@Nullable JsonNode root, UnaryOperator<JsonNode> leafHandler) {
        if (Objects.isNull(root)) {
            return null;
        }

        JsonNode result = root;
        Deque<TransformFrame> stack = new ArrayDeque<>();
        // 根节点：parent 为 null，field/index 占位
        stack.push(new TransformFrame(null, null, -1, root));
        while (!stack.isEmpty()) {
            TransformFrame frame = stack.pop();
            JsonNode value = frame.value();
            switch (value) {
                // 对象：子字段入栈，稍后处理叶子
                case ObjectNode obj -> {
                    for (String name : obj.propertyNames()) {
                        JsonNode child = obj.get(name);
                        if (Objects.isNull(child)) {
                            continue;
                        }
                        stack.push(new TransformFrame(obj, name, -1, child));
                    }
                }
                // 数组：按索引入栈
                case ArrayNode arr -> {
                    for (int i = 0, n = arr.size(); i < n; i++) {
                        JsonNode child = arr.get(i);
                        if (Objects.isNull(child)) {
                            continue;
                        }
                        stack.push(new TransformFrame(arr, null, i, child));
                    }
                }
                default -> {
                    JsonNode next = leafHandler.apply(value);
                    JsonNode parent = frame.parent();
                    // 根为标量叶子：整体替换返回值
                    if (Objects.isNull(parent)) {
                        result = next;
                        continue;
                    }
                    // 写回父 ObjectNode 或 ArrayNode
                    if (parent instanceof ObjectNode object) {
                        object.set(Objects.requireNonNull(frame.field()), next);
                    } else if (parent instanceof ArrayNode array) {
                        array.set(frame.index(), next);
                    }
                }
            }
        }
        return result;
    }

    /**
     * 深层按键排序后输出字符串，不改原节点；数字保持原文（依赖树中的 {@link RawNumberNode}）。
     *
     * @param node JSON 树
     * @return 排序后的 JSON 字符串；{@code null} 时返回空串
     */
    public String sort(@Nullable JsonNode node) {
        if (Objects.isNull(node)) {
            return "";
        }
        return sortMapper.writeValueAsString(node);
    }

    /**
     * 对 JSON 字节数组按键名排序；经 {@link RawNumberDeserializer} 读树后委托 {@link #sort(JsonNode)}。
     *
     * @param bytes JSON 字节数组
     * @return 排序后的 JSON 字符串，输入为空返回空字符串
     * @throws BusinessException 当反序列化或序列化失败时抛出
     */
    public String sort(byte @Nullable [] bytes) {
        if (Collections.isEmpty(bytes)) {
            return "";
        }
        return sort(sortMapper.readValue(bytes, JsonNode.class));
    }

    /**
     * 首段的键：{@code items[0].id} → {@code items}；{@code [0].a} → 空串。
     *
     * @param path 点分路径；可空
     * @return 首段属性名；无属性首段时为空串
     */
    public static String head(@Nullable String path) {
        if (Strings.isBlank(path)) {
            return "";
        }
        List<Segment> segments = compileUncached(path.trim());
        if (segments.isEmpty()) {
            return "";
        }
        Segment first = segments.getFirst();
        if (first.kind() != SegmentKind.PROPERTY) {
            return "";
        }
        return Objects.requireNonNullElse(first.name(), "");
    }

    /**
     * 末段的键，去掉尾部下标或通配：{@code items[].sku} → {@code sku}，{@code a.tags[0]} → {@code tags}。
     *
     * @param path 点分路径；可空
     * @return 叶子键；空路径或没有属性段时为空串
     */
    public static String leaf(@Nullable String path) {
        if (Strings.isBlank(path)) {
            return "";
        }
        List<Segment> segments = compileUncached(path.trim());
        // 从后往前找最后一个属性段（跳过尾部 INDEX / WILDCARD）
        for (int i = segments.size() - 1; i >= 0; i--) {
            Segment segment = segments.get(i);
            if (segment.kind() == SegmentKind.PROPERTY) {
                return Objects.requireNonNullElse(segment.name(), "");
            }
        }
        return "";
    }

    /**
     * 拼下级路径：空路径时只返回 {@code key}。
     *
     * @param path 已有路径
     * @param key  下级键
     * @return 拼接结果
     */
    public static String child(String path, String key) {
        if (Strings.isBlank(path)) {
            return key;
        }
        return path + PATH_DOT + key;
    }

    /**
     * 拼下标：{@code path[index]}。
     *
     * @param path  已有路径
     * @param index 数组下标
     * @return 拼接结果
     */
    public static String index(String path, int index) {
        return path + PATH_BRACKET_OPEN + index + PATH_BRACKET_CLOSE;
    }

    /**
     * 获取 {@link JsonNode} 的文本值。
     *
     * @param node JSON 节点
     * @return 文本值，节点为 {@code null} 返回 {@code null}
     */
    public @Nullable String asString(@Nullable JsonNode node) {
        return Objects.nonNull(node) ? node.asString() : null;
    }

    /**
     * 获取 {@link JsonNode} 的布尔值。
     *
     * @param node JSON 节点
     * @return 布尔值，节点为 {@code null} 返回 {@code false}
     */
    public boolean asBoolean(@Nullable JsonNode node) {
        return Objects.nonNull(node) && node.asBoolean();
    }

    /**
     * 获取 {@link JsonNode} 的整数值。
     *
     * @param node JSON 节点
     * @return 整数值，节点为 {@code null} 返回 {@code 0}
     */
    public int asInt(@Nullable JsonNode node) {
        return Objects.nonNull(node) ? node.asInt() : 0;
    }

    /**
     * 获取 {@link JsonNode} 的双精度浮点值。
     *
     * @param node JSON 节点
     * @return 双精度浮点值，节点为 {@code null} 返回 {@code 0.0}
     */
    public double asDouble(@Nullable JsonNode node) {
        return Objects.nonNull(node) ? node.asDouble() : 0.0;
    }

    /**
     * 获取 {@link JsonNode} 的长整型值。
     *
     * @param node JSON 节点
     * @return 长整型值，节点为 {@code null} 返回 {@code 0L}
     */
    public long asLong(@Nullable JsonNode node) {
        return Objects.nonNull(node) ? node.asLong() : 0L;
    }

    /**
     * 节点是否「有值」：非 {@code null} 且非 JSON {@code null}。
     *
     * @param node JSON 节点；可 null
     * @return 有值 {@code true}
     */
    @Contract("null -> false")
    public boolean hasValue(@Nullable JsonNode node) {
        return Objects.nonNull(node) && !node.isNull();
    }

    /**
     * 将节点规范为可比字符串：标量 {@link JsonNode#asString()} 后 trim；对象/数组走 {@link #obj2str}。
     *
     * @param node JSON 节点；可 null
     * @return 规范化字符串；无值时空串
     */
    public String normalizeNode(@Nullable JsonNode node) {
        if (!hasValue(node)) {
            return "";
        }

        JsonNode present = Objects.requireNonNull(node);
        if (present.isValueNode()) {
            return present.asString().trim();
        }

        return Objects.requireNonNullElse(obj2str(present), "");
    }

    /**
     * 两节点规范化字符串是否相等。
     *
     * @param left  左节点；可 null
     * @param right 右节点；可 null
     * @return 双方有值且规范化后相等 → true
     */
    public boolean nodesEqual(@Nullable JsonNode left, @Nullable JsonNode right) {
        if (!hasValue(left) || !hasValue(right)) {
            return false;
        }

        return normalizeNode(left).equals(normalizeNode(right));
    }

    /**
     * 命中项：具体路径（如 {@code items[1].id}）与节点。
     *
     * @param path 从根到该节点的具体路径；根为空串
     * @param node 命中节点
     * @author alpha
     * @since 2026/12/9
     */
    public record Match(String path, JsonNode node) {
    }

    /**
     * {@link #walk} 回调的下一步动作。
     *
     * @author alpha
     * @since 2026/12/9
     */
    public enum Visit {
        /**
         * 继续深入当前节点的子节点。
         */
        CONTINUE,
        /**
         * 不深入当前节点的子节点。
         */
        SKIP,
        /**
         * 结束整次遍历。
         */
        STOP
    }

    /**
     * {@link #walk} 的遍历顺序。
     *
     * @author alpha
     * @since 2026/12/9
     */
    public enum Order {
        /**
         * 深度优先；子节点按文档顺序访问。
         */
        DEPTH_FIRST,
        /**
         * 广度优先。
         */
        BREADTH_FIRST
    }

    /**
     * 树遍历访问器；根节点路径为空串、深度为 0。
     *
     * @author alpha
     * @since 2026/12/9
     */
    @FunctionalInterface
    public interface Visitor {
        /**
         * 访问一个节点。
         *
         * @param path  从根到当前节点的路径
         * @param node  当前节点
         * @param depth 深度；根为 0
         * @return 下一步动作
         */
        Visit visit(String path, JsonNode node, int depth);
    }

    /**
     * 路径段种类。
     *
     * @author alpha
     * @since 2026/12/9
     */
    private enum SegmentKind {
        /**
         * 对象属性名；遇数组且名为纯数字时按下游标处理。
         */
        PROPERTY,
        /**
         * 显式数组下标 {@code [n]}。
         */
        INDEX,
        /**
         * 数组通配 {@code []}。
         */
        WILDCARD
    }

    /**
     * 编译后的路径段。
     *
     * @param kind  种类
     * @param name  属性名；仅 {@link SegmentKind#PROPERTY} 有值，其余为 {@code null}
     * @param index 下标；仅 {@link SegmentKind#INDEX} 有意义，其余为 -1
     * @author alpha
     * @since 2026/12/9
     */
    private record Segment(SegmentKind kind, @Nullable String name, int index) {
        /**
         * 创建属性段。
         *
         * @param name 属性名
         * @return 路径段
         */
        private static Segment property(String name) {
            return new Segment(SegmentKind.PROPERTY, name, -1);
        }

        /**
         * 创建下标段。
         *
         * @param index 数组下标
         * @return 路径段
         */
        private static Segment index(int index) {
            return new Segment(SegmentKind.INDEX, null, index);
        }

        /**
         * 创建通配段。
         *
         * @return 路径段
         */
        private static Segment wildcard() {
            return new Segment(SegmentKind.WILDCARD, null, -1);
        }
    }

    /**
     * 路径遍历命中：含父节点与在父中的位置，供删除使用。
     *
     * @param path   从根到该节点的具体路径
     * @param parent 父节点；根命中时为 {@code null}
     * @param key    在父对象中的键；数组子节点时为 {@code null}
     * @param index  在父数组中的下标；对象子节点时为 -1
     * @param value  命中节点
     * @author alpha
     * @since 2026/12/9
     */
    private record Hit(String path, @Nullable JsonNode parent, @Nullable String key, int index, JsonNode value) {
    }

    /**
     * 路径匹配栈帧。
     *
     * @param node     当前节点
     * @param path     从根到当前节点的路径
     * @param segIndex 待匹配的段下标
     * @param parent   父节点；根为 {@code null}
     * @param key      在父对象中的键；可空
     * @param index    在父数组中的下标；非数组为 -1
     * @author alpha
     * @since 2026/12/9
     */
    private record Frame(JsonNode node, String path, int segIndex, @Nullable JsonNode parent,
                         @Nullable String key, int index) {
    }

    /**
     * {@link #walk} 用的遍历栈帧。
     *
     * @param node  当前节点
     * @param path  从根到当前节点的路径；根为空串
     * @param depth 深度；根为 0
     * @author alpha
     * @since 2026/12/9
     */
    private record WalkFrame(JsonNode node, String path, int depth) {
    }

    /**
     * {@link #transform} 用的栈帧：记录父节点及在父中的位置。
     *
     * @param parent 父节点；根为 {@code null}
     * @param field  在父对象中的字段名；数组子节点时为 {@code null}
     * @param index  在父数组中的下标；对象子节点时为 -1
     * @param value  当前节点
     * @author alpha
     * @since 2026/12/9
     */
    private record TransformFrame(@Nullable JsonNode parent, @Nullable String field, int index, JsonNode value) {
    }

    /**
     * 编译路径；结果写入访问序缓存，超出上限淘汰最久未用项。
     *
     * @param path 点分路径
     * @return 不可变的段列表
     */
    private List<Segment> compile(String path) {
        synchronized (pathCacheLock) {
            List<Segment> cached = pathCache.get(path);
            if (Objects.nonNull(cached)) {
                return cached;
            }
            List<Segment> compiled = List.copyOf(compileUncached(path));
            pathCache.put(path, compiled);
            while (pathCache.size() > pathCacheSize) {
                pathCache.remove(pathCache.keySet().iterator().next());
            }
            return compiled;
        }
    }

    /**
     * 无缓存编译路径为段列表。
     *
     * @param path 点分路径
     * @return 可变的段列表
     */
    private static List<Segment> compileUncached(String path) {
        List<Segment> segments = new ArrayList<>();
        StringBuilder buffer = new StringBuilder();
        int i = 0;
        int length = path.length();
        while (i < length) {
            char ch = path.charAt(i);
            if (ch == PATH_DOT) {
                flushProperty(buffer, segments);
                i++;
                continue;
            }
            if (ch == PATH_BRACKET_OPEN) {
                flushProperty(buffer, segments);
                int close = path.indexOf(PATH_BRACKET_CLOSE, i + 1);
                if (close < 0) {
                    break;
                }
                String inside = path.substring(i + 1, close);
                if (inside.isEmpty()) {
                    segments.add(Segment.wildcard());
                } else {
                    segments.add(Segment.index(Integer.parseInt(inside)));
                }
                i = close + 1;
                continue;
            }
            buffer.append(ch);
            i++;
        }
        flushProperty(buffer, segments);
        return segments;
    }

    /**
     * 把缓冲中的属性名刷成段。
     *
     * @param buffer   属性名缓冲
     * @param segments 段列表
     */
    private static void flushProperty(StringBuilder buffer, List<Segment> segments) {
        if (buffer.isEmpty()) {
            return;
        }
        segments.add(Segment.property(buffer.toString()));
        buffer.setLength(0);
    }

    /**
     * 显式栈路径遍历，按文档顺序产出命中。
     *
     * @param root     树根
     * @param segments 已编译的路径段
     * @return 命中列表；无命中为空列表
     */
    private List<Hit> traverse(JsonNode root, List<Segment> segments) {
        List<Hit> hits = new ArrayList<>();
        Deque<Frame> stack = new ArrayDeque<>();
        stack.push(new Frame(root, "", 0, null, null, -1));

        while (!stack.isEmpty()) {
            Frame frame = stack.pop();
            // 段已耗尽 → 当前节点即命中
            if (frame.segIndex() >= segments.size()) {
                hits.add(new Hit(frame.path(), frame.parent(), frame.key(), frame.index(), frame.node()));
                continue;
            }

            Segment segment = segments.get(frame.segIndex());
            JsonNode node = frame.node();
            int nextIndex = frame.segIndex() + 1;

            switch (segment.kind()) {
                case PROPERTY -> {
                    String name = segment.name();
                    if (Objects.isNull(name)) {
                        break;
                    }
                    if (node.isObject()) {
                        // 对象取字段；缺失则本分支无结果（通配场景下其它元素继续）
                        JsonNode child = node.get(name);
                        if (Objects.isNull(child) || child.isMissingNode()) {
                            break;
                        }
                        stack.push(new Frame(child, appendProperty(frame.path(), name), nextIndex, node, name, -1));
                    } else if (node.isArray() && isDigits(name)) {
                        // 纯数字属性名遇数组 → 与 [n] 等价
                        int idx = Integer.parseInt(name);
                        if (idx < 0 || idx >= node.size()) {
                            break;
                        }
                        JsonNode child = node.get(idx);
                        if (Objects.isNull(child)) {
                            break;
                        }
                        stack.push(new Frame(child, appendIndex(frame.path(), idx), nextIndex, node, null, idx));
                    }
                }
                case INDEX -> {
                    // 显式下标只作用于数组
                    if (!node.isArray()) {
                        break;
                    }
                    int idx = segment.index();
                    if (idx < 0 || idx >= node.size()) {
                        break;
                    }
                    JsonNode child = node.get(idx);
                    if (Objects.isNull(child)) {
                        break;
                    }
                    stack.push(new Frame(child, appendIndex(frame.path(), idx), nextIndex, node, null, idx));
                }
                case WILDCARD -> {
                    // 通配：数组每一项各开一条分支；逆序入栈以保证弹出为文档序
                    if (!node.isArray()) {
                        break;
                    }
                    int size = node.size();
                    for (int i = size - 1; i >= 0; i--) {
                        JsonNode child = node.get(i);
                        if (Objects.isNull(child)) {
                            continue;
                        }
                        stack.push(new Frame(child, appendIndex(frame.path(), i), nextIndex, node, null, i));
                    }
                }
            }
        }
        return hits;
    }

    /**
     * 深度优先遍历：先访问节点，再按文档顺序访问子节点。
     *
     * @param root    树根
     * @param visitor 访问回调
     */
    private void walkDepthFirst(JsonNode root, Visitor visitor) {
        Deque<WalkFrame> stack = new ArrayDeque<>();
        stack.push(new WalkFrame(root, "", 0));

        while (!stack.isEmpty()) {
            WalkFrame frame = stack.pop();
            // 先访问当前节点
            Visit visit = visitor.visit(frame.path(), frame.node(), frame.depth());
            if (visit == Visit.STOP) {
                return;
            }
            // SKIP 或叶子：不入子节点
            if (visit == Visit.SKIP || !frame.node().isContainer()) {
                continue;
            }
            // 子节点逆序入栈，弹出时即为文档顺序
            pushChildrenReverse(stack, frame);
        }
    }

    /**
     * 广度优先遍历：按层访问，同层保持文档顺序。
     *
     * @param root    树根
     * @param visitor 访问回调
     */
    private void walkBreadthFirst(JsonNode root, Visitor visitor) {
        Deque<WalkFrame> queue = new ArrayDeque<>();
        queue.add(new WalkFrame(root, "", 0));

        while (!queue.isEmpty()) {
            WalkFrame frame = queue.poll();
            Visit visit = visitor.visit(frame.path(), frame.node(), frame.depth());
            if (visit == Visit.STOP) {
                return;
            }
            if (visit == Visit.SKIP || !frame.node().isContainer()) {
                continue;
            }
            // 子节点按文档顺序入队
            pushChildrenForward(queue, frame);
        }
    }

    /**
     * 深度优先：子节点逆序入栈，弹出时为文档顺序。
     *
     * @param stack 遍历栈
     * @param frame 当前帧
     */
    private static void pushChildrenReverse(Deque<WalkFrame> stack, WalkFrame frame) {
        JsonNode node = frame.node();
        int childDepth = frame.depth() + 1;
        if (node instanceof ObjectNode object) {
            List<String> names = new ArrayList<>(object.propertyNames());
            for (int i = names.size() - 1; i >= 0; i--) {
                String name = names.get(i);
                JsonNode child = object.get(name);
                if (Objects.isNull(child)) {
                    continue;
                }
                stack.push(new WalkFrame(child, appendProperty(frame.path(), name), childDepth));
            }
            return;
        }
        if (node instanceof ArrayNode array) {
            for (int i = array.size() - 1; i >= 0; i--) {
                JsonNode child = array.get(i);
                if (Objects.isNull(child)) {
                    continue;
                }
                stack.push(new WalkFrame(child, appendIndex(frame.path(), i), childDepth));
            }
        }
    }

    /**
     * 广度优先：子节点按文档顺序入队。
     *
     * @param queue 遍历队列
     * @param frame 当前帧
     */
    private static void pushChildrenForward(Deque<WalkFrame> queue, WalkFrame frame) {
        JsonNode node = frame.node();
        int childDepth = frame.depth() + 1;
        if (node instanceof ObjectNode object) {
            for (String name : object.propertyNames()) {
                JsonNode child = object.get(name);
                if (Objects.isNull(child)) {
                    continue;
                }
                queue.add(new WalkFrame(child, appendProperty(frame.path(), name), childDepth));
            }
            return;
        }
        if (node instanceof ArrayNode array) {
            int size = array.size();
            for (int i = 0; i < size; i++) {
                JsonNode child = array.get(i);
                if (Objects.isNull(child)) {
                    continue;
                }
                queue.add(new WalkFrame(child, appendIndex(frame.path(), i), childDepth));
            }
        }
    }

    /**
     * 拼接属性路径段。
     *
     * @param path 已有路径；空串表示根
     * @param key  属性名
     * @return 拼接结果
     */
    private static String appendProperty(String path, String key) {
        return path.isEmpty() ? key : path + PATH_DOT + key;
    }

    /**
     * 拼接下标路径段。
     *
     * @param path  已有路径
     * @param index 数组下标
     * @return 拼接结果
     */
    private static String appendIndex(String path, int index) {
        return path + PATH_BRACKET_OPEN + index + PATH_BRACKET_CLOSE;
    }

    /**
     * 判断字符串是否为纯数字（用于 {@code items.0} 按下标处理）。
     *
     * @param value 待判断字符串；可为 {@code null}
     * @return 非空且每位都是数字时为 {@code true}
     */
    private static boolean isDigits(@Nullable String value) {
        if (Objects.isNull(value) || value.isEmpty()) {
            return false;
        }
        int length = value.length();
        for (int i = 0; i < length; i++) {
            if (!Character.isDigit(value.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * 取段在对象上的键：属性名，或下标的十进制字符串。
     *
     * @param segment 路径段
     * @return 键；通配段返回 {@code null}
     */
    private static @Nullable String propertyKey(Segment segment) {
        if (segment.kind() == SegmentKind.PROPERTY) {
            return segment.name();
        }
        if (segment.kind() == SegmentKind.INDEX) {
            return Integer.toString(segment.index());
        }
        return null;
    }

    /**
     * 取段在数组上的下标：显式 INDEX，或纯数字 PROPERTY。
     *
     * @param segment 路径段
     * @return 下标；无法作为下标时返回 {@code null}
     */
    private static @Nullable Integer arrayIndex(Segment segment) {
        if (segment.kind() == SegmentKind.INDEX) {
            return segment.index();
        }
        if (segment.kind() == SegmentKind.PROPERTY) {
            String name = segment.name();
            if (Objects.nonNull(name) && isDigits(name)) {
                return Integer.parseInt(name);
            }
        }
        return null;
    }

    /**
     * 下一段是否要求当前子节点为数组。
     *
     * @param next 下一段
     * @return 需要数组时为 {@code true}
     */
    private static boolean expectsArray(Segment next) {
        return next.kind() == SegmentKind.INDEX
            || next.kind() == SegmentKind.WILDCARD
            || (next.kind() == SegmentKind.PROPERTY && isDigits(next.name()));
    }

    /**
     * 将数组扩容到至少能容纳目标下标（用 null 填充）。
     *
     * @param array 可变数组
     * @param index 目标下标
     */
    private static void ensureArraySize(ArrayNode array, int index) {
        while (array.size() <= index) {
            array.addNull();
        }
    }

    /**
     * 中间节点不可用：缺失、JSON null，或类型与下一段不匹配。
     *
     * @param node 中间节点；可为 {@code null}
     * @param next 下一段
     * @return 不可用时为 {@code true}
     */
    private static boolean invalidNode(@Nullable JsonNode node, Segment next) {
        if (Objects.isNull(node) || node.isNull()) {
            return true;
        }
        return expectsArray(next) ? !node.isArray() : !node.isObject();
    }
}
