package org.icann.rdapconformance.validator.json;

import java.io.UnsupportedEncodingException;
import java.lang.reflect.Array;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.cfg.JsonNodeFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Single entry point for JSON handling (Jackson 3).
 *
 * <p>Besides the shared {@link JsonMapper}, this class reproduces the observable behaviour of the
 * legacy {@code org.json} model that RDAP conformance results depend on: compact serialization
 * (key order, string escaping, number formatting) and JSON pointer queries. Keeping those
 * semantics guarantees that result values and messages stay byte-for-byte identical.
 */
public final class RdapJson {

  /**
   * Shared, thread-safe mapper. Duplicate keys are rejected, floating point numbers are kept as
   * exact {@link java.math.BigDecimal}s and trailing content after the root value is ignored.
   */
  public static final JsonMapper MAPPER = JsonMapper.builder()
      .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
      .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
      .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
      .disable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
      .enable(JsonNodeFeature.USE_BIG_DECIMAL_FOR_FLOATS)
      .disable(JsonNodeFeature.STRIP_TRAILING_BIGDECIMAL_ZEROES)
      .build();

  private RdapJson() {
  }

  public static JsonNode parse(String content) throws JacksonException {
    if (content == null || content.isBlank()) {
      throw new RdapJsonException("Content cannot be null or empty");
    }
    JsonNode node = MAPPER.readTree(content);
    if (node == null || node.isMissingNode()) {
      throw new RdapJsonException("Content cannot be null or empty");
    }
    return node;
  }

  public static ObjectNode parseObject(String content) throws JacksonException {
    JsonNode node = parse(content);
    if (!node.isObject()) {
      throw new RdapJsonException("A JSONObject text must begin with '{'");
    }
    return (ObjectNode) node;
  }

  public static ArrayNode parseArray(String content) throws JacksonException {
    JsonNode node = parse(content);
    if (!node.isArray()) {
      throw new RdapJsonException("A JSONArray text must start with '['");
    }
    return (ArrayNode) node;
  }

  public static ObjectNode createObject() {
    return MAPPER.createObjectNode();
  }

  public static ArrayNode createArray() {
    return MAPPER.createArrayNode();
  }

  // ---------------------------------------------------------------------------------------------
  // JSON pointer (legacy org.json semantics)
  // ---------------------------------------------------------------------------------------------

  /**
   * Resolves a JSON pointer ({@code #/a/0/b} or {@code /a/0/b}). A missing object key yields
   * {@code null} (and a subsequent token on {@code null} fails), an out of range or non numeric
   * array index fails with a {@link RdapJsonException}, exactly like {@code JSONObject#query}.
   */
  public static JsonNode query(JsonNode document, String pointer) {
    JsonNode current = document;
    for (String token : pointerTokens(pointer)) {
      if (current != null && current.isObject()) {
        current = current.get(unescape(token));
      } else if (current != null && current.isArray()) {
        current = readByIndexToken(current, token);
      } else {
        throw new RdapJsonException(String.format(
            "value [%s] is not an array or object therefore its key %s cannot be resolved",
            valueToString(current), token));
      }
    }
    return current;
  }

  /**
   * Same as {@link #query(JsonNode, String)} but returns {@code null} instead of failing.
   */
  public static JsonNode optQuery(JsonNode document, String pointer) {
    try {
      return query(document, pointer);
    } catch (RdapJsonException e) {
      return null;
    }
  }

  static List<String> pointerTokens(String pointer) {
    if (pointer == null) {
      throw new NullPointerException("pointer cannot be null");
    }
    if (pointer.isEmpty() || pointer.equals("#")) {
      return Collections.emptyList();
    }
    String refs;
    if (pointer.startsWith("#/")) {
      try {
        refs = URLDecoder.decode(pointer.substring(2), "utf-8");
      } catch (UnsupportedEncodingException e) {
        throw new IllegalStateException(e);
      }
    } else if (pointer.startsWith("/")) {
      refs = pointer.substring(1);
    } else {
      throw new IllegalArgumentException("a JSON pointer should start with '/' or '#/'");
    }
    List<String> tokens = new ArrayList<>();
    int slashIdx = -1;
    int prevSlashIdx;
    do {
      prevSlashIdx = slashIdx + 1;
      slashIdx = refs.indexOf('/', prevSlashIdx);
      if (prevSlashIdx == slashIdx || prevSlashIdx == refs.length()) {
        tokens.add("");
      } else if (slashIdx >= 0) {
        tokens.add(unescape(refs.substring(prevSlashIdx, slashIdx)));
      } else {
        tokens.add(unescape(refs.substring(prevSlashIdx)));
      }
    } while (slashIdx >= 0);
    return tokens;
  }

  private static String unescape(String token) {
    return token.replace("~1", "/").replace("~0", "~")
        .replace("\\\"", "\"")
        .replace("\\\\", "\\");
  }

  private static JsonNode readByIndexToken(JsonNode array, String indexToken) {
    int index;
    try {
      index = Integer.parseInt(indexToken);
    } catch (NumberFormatException e) {
      throw new RdapJsonException(String.format("%s is not an array index", indexToken), e);
    }
    if (index >= array.size()) {
      throw new RdapJsonException(String.format(
          "index %s is out of bounds - the array has %d elements", indexToken, array.size()));
    }
    if (index < 0) {
      throw new RdapJsonException("Error reading value at index position " + index);
    }
    return array.get(index);
  }

  // ---------------------------------------------------------------------------------------------
  // Legacy (org.json compatible) serialization
  // ---------------------------------------------------------------------------------------------

  /**
   * Text form of a node as returned by Jackson 2 {@code JsonNode#asText()}: containers and
   * missing nodes yield an empty string and JSON {@code null} yields {@code "null"} (Jackson 3
   * {@code asString()} fails on containers and returns an empty string for {@code null}).
   */
  public static String asLegacyText(JsonNode node) {
    if (node.isNull()) {
      return "null";
    }
    return node.asString("");
  }

  /**
   * String form of a value as produced by {@code String.valueOf(jsonObject.query(...))}: strings
   * are returned raw, containers are serialized compactly, missing values print {@code null}.
   */
  public static String valueToString(JsonNode node) {
    if (node == null || node.isMissingNode() || node.isNull()) {
      return "null";
    }
    if (node.isString()) {
      return node.asString();
    }
    if (node.isNumber()) {
      return node.numberValue().toString();
    }
    return toLegacyString(node);
  }

  /**
   * Compact serialization identical to {@code JSONObject#toString()} / {@code JSONArray#toString()}
   * (object keys are emitted in {@link HashMap} iteration order, as org.json does).
   */
  public static String toLegacyString(JsonNode node) {
    StringBuilder sb = new StringBuilder();
    write(node, sb);
    return sb.toString();
  }

  /**
   * Object keys in the iteration order of the legacy org.json object.
   */
  public static Iterable<String> legacyKeys(JsonNode object) {
    return legacyMap(object).keySet();
  }

  private static Map<String, JsonNode> legacyMap(JsonNode object) {
    Map<String, JsonNode> map = new HashMap<>();
    for (Map.Entry<String, JsonNode> e : object.properties()) {
      map.put(e.getKey(), e.getValue());
    }
    return map;
  }

  private static void write(JsonNode node, StringBuilder sb) {
    if (node == null || node.isMissingNode() || node.isNull()) {
      sb.append("null");
    } else if (node.isObject()) {
      sb.append('{');
      boolean first = true;
      for (Map.Entry<String, JsonNode> e : legacyMap(node).entrySet()) {
        if (!first) {
          sb.append(',');
        }
        first = false;
        quote(e.getKey(), sb);
        sb.append(':');
        write(e.getValue(), sb);
      }
      sb.append('}');
    } else if (node.isArray()) {
      sb.append('[');
      for (int i = 0; i < node.size(); i++) {
        if (i > 0) {
          sb.append(',');
        }
        write(node.get(i), sb);
      }
      sb.append(']');
    } else if (node.isString()) {
      quote(node.asString(), sb);
    } else if (node.isNumber()) {
      sb.append(numberToString(node.numberValue()));
    } else if (node.isBoolean()) {
      sb.append(node.booleanValue());
    } else {
      quote(node.toString(), sb);
    }
  }

  private static final Pattern LEGACY_NUMBER_PATTERN =
      Pattern.compile("-?(?:0|[1-9]\\d*)(?:\\.\\d+)?(?:[eE][+-]?\\d+)?");

  /**
   * Indented serialization identical to {@code JSONObject.wrap(value).toString(indentFactor)}
   * (e.g. {@code new JSONObject(map).toString(4)} or {@code new JSONArray(list).toString(2)}).
   *
   * <p>Accepts plain Java values: {@link Map}s (entries with a {@code null} value are omitted and
   * keys are emitted in the order of the legacy {@code HashMap}), {@link Collection}s and arrays
   * ({@code null} elements print {@code null}), strings, numbers, booleans, enums (their name),
   * {@link JsonNode}s ({@link tools.jackson.databind.node.NullNode} replaces
   * {@code JSONObject.NULL}) and any other object through its {@code toString()} (as org.json does
   * for {@code java.*} types such as {@link java.net.URI}; Java beans are not supported).</p>
   */
  public static String toLegacyString(Object value, int indentFactor) {
    StringBuilder sb = new StringBuilder();
    writeLegacy(value, sb, indentFactor, 0);
    return sb.toString();
  }

  private static void writeLegacy(Object value, StringBuilder sb, int indentFactor, int indent) {
    if (value == null) {
      sb.append("null");
    } else if (value instanceof JsonNode node) {
      if (node.isObject()) {
        writeLegacyObject(new ArrayList<>(legacyMap(node).entrySet()), sb, indentFactor, indent);
      } else if (node.isArray()) {
        List<Object> items = new ArrayList<>(node.size());
        node.forEach(items::add);
        writeLegacyArray(items, sb, indentFactor, indent);
      } else {
        write(node, sb);
      }
    } else if (value instanceof Map<?, ?> map) {
      Map<String, Object> legacy = new HashMap<>(map.size());
      for (Map.Entry<?, ?> e : map.entrySet()) {
        if (e.getKey() == null) {
          throw new NullPointerException("Null key.");
        }
        if (e.getValue() != null) {
          legacy.put(String.valueOf(e.getKey()), e.getValue());
        }
      }
      writeLegacyObject(new ArrayList<>(legacy.entrySet()), sb, indentFactor, indent);
    } else if (value instanceof Collection<?> collection) {
      writeLegacyArray(new ArrayList<>(collection), sb, indentFactor, indent);
    } else if (value.getClass().isArray()) {
      int length = Array.getLength(value);
      List<Object> items = new ArrayList<>(length);
      for (int i = 0; i < length; i++) {
        items.add(Array.get(value, i));
      }
      writeLegacyArray(items, sb, indentFactor, indent);
    } else if (value instanceof Number number) {
      String numberAsString = numberToString(number);
      if (LEGACY_NUMBER_PATTERN.matcher(numberAsString).matches()) {
        sb.append(numberAsString);
      } else {
        quote(numberAsString, sb);
      }
    } else if (value instanceof Boolean) {
      sb.append(value);
    } else if (value instanceof Enum<?> e) {
      quote(e.name(), sb);
    } else {
      quote(value.toString(), sb);
    }
  }

  private static void writeLegacyObject(List<? extends Map.Entry<String, ?>> entries,
      StringBuilder sb, int indentFactor, int indent) {
    sb.append('{');
    if (entries.size() == 1) {
      Map.Entry<String, ?> entry = entries.get(0);
      quote(entry.getKey(), sb);
      sb.append(':');
      if (indentFactor > 0) {
        sb.append(' ');
      }
      writeLegacy(entry.getValue(), sb, indentFactor, indent);
    } else if (!entries.isEmpty()) {
      int newIndent = indent + indentFactor;
      boolean needsComma = false;
      for (Map.Entry<String, ?> entry : entries) {
        if (needsComma) {
          sb.append(',');
        }
        if (indentFactor > 0) {
          sb.append('\n');
        }
        sb.append(" ".repeat(newIndent));
        quote(entry.getKey(), sb);
        sb.append(':');
        if (indentFactor > 0) {
          sb.append(' ');
        }
        writeLegacy(entry.getValue(), sb, indentFactor, newIndent);
        needsComma = true;
      }
      if (indentFactor > 0) {
        sb.append('\n');
      }
      sb.append(" ".repeat(indent));
    }
    sb.append('}');
  }

  private static void writeLegacyArray(List<Object> items, StringBuilder sb, int indentFactor,
      int indent) {
    sb.append('[');
    if (items.size() == 1) {
      writeLegacy(items.get(0), sb, indentFactor, indent);
    } else if (!items.isEmpty()) {
      int newIndent = indent + indentFactor;
      boolean needsComma = false;
      for (Object item : items) {
        if (needsComma) {
          sb.append(',');
        }
        if (indentFactor > 0) {
          sb.append('\n');
        }
        sb.append(" ".repeat(newIndent));
        writeLegacy(item, sb, indentFactor, newIndent);
        needsComma = true;
      }
      if (indentFactor > 0) {
        sb.append('\n');
      }
      sb.append(" ".repeat(indent));
    }
    sb.append(']');
  }

  // ---------------------------------------------------------------------------------------------
  // org.json compatible accessors (same defaults, coercions and failure conditions)
  // ---------------------------------------------------------------------------------------------

  /**
   * {@code JSONObject#isNull(key)}: true when the key is absent or holds JSON null.
   */
  public static boolean isNull(JsonNode object, String key) {
    JsonNode value = object == null ? null : object.get(key);
    return value == null || value.isNull();
  }

  /**
   * {@code JSONObject#optString(key)}: {@code ""} when absent or null, the raw string for strings
   * and the legacy string form for any other value.
   */
  public static String optString(JsonNode object, String key) {
    return optString(object, key, "");
  }

  public static String optString(JsonNode object, String key, String defaultValue) {
    JsonNode value = object == null ? null : object.get(key);
    if (value == null || value.isNull()) {
      return defaultValue;
    }
    return valueToString(value);
  }

  /**
   * {@code JSONObject#getString(key)}: fails unless the value is a JSON string.
   */
  public static String getString(JsonNode object, String key) {
    JsonNode value = get(object, key);
    if (!value.isString()) {
      throw wrongType(key, "string");
    }
    return value.asString();
  }

  /**
   * {@code JSONObject#getJSONArray(key)}: fails unless the value is a JSON array.
   */
  public static ArrayNode getArray(JsonNode object, String key) {
    JsonNode value = get(object, key);
    if (!value.isArray()) {
      throw wrongType(key, "JSONArray");
    }
    return (ArrayNode) value;
  }

  /**
   * {@code JSONObject#getJSONObject(key)}: fails unless the value is a JSON object.
   */
  public static ObjectNode getObject(JsonNode object, String key) {
    JsonNode value = get(object, key);
    if (!value.isObject()) {
      throw wrongType(key, "JSONObject");
    }
    return (ObjectNode) value;
  }

  /**
   * {@code JSONObject#optJSONArray(key)}: the array or {@code null}.
   */
  public static ArrayNode optArray(JsonNode object, String key) {
    JsonNode value = object == null ? null : object.get(key);
    return value != null && value.isArray() ? (ArrayNode) value : null;
  }

  /**
   * {@code JSONObject#optJSONObject(key)}: the object or {@code null}.
   */
  public static ObjectNode optObject(JsonNode object, String key) {
    JsonNode value = object == null ? null : object.get(key);
    return value != null && value.isObject() ? (ObjectNode) value : null;
  }

  /**
   * {@code JSONObject#get(key)}: fails when the key is absent (JSON null is returned).
   */
  public static JsonNode get(JsonNode object, String key) {
    if (key == null) {
      throw new RdapJsonException("Null key.");
    }
    JsonNode value = object == null ? null : object.get(key);
    if (value == null) {
      throw new RdapJsonException("JSONObject[" + quote(key) + "] not found.");
    }
    return value;
  }

  /**
   * Plain Java view as produced by {@code toMap()} / {@code toList()}: {@link HashMap}s,
   * {@link ArrayList}s, strings, numbers, booleans and {@code null}.
   */
  public static Object toJava(JsonNode node) {
    if (node == null || node.isNull() || node.isMissingNode()) {
      return null;
    }
    if (node.isObject()) {
      Map<String, Object> map = new HashMap<>();
      for (Map.Entry<String, JsonNode> e : node.properties()) {
        map.put(e.getKey(), toJava(e.getValue()));
      }
      return map;
    }
    if (node.isArray()) {
      List<Object> list = new ArrayList<>(node.size());
      for (JsonNode item : node) {
        list.add(toJava(item));
      }
      return list;
    }
    if (node.isString()) {
      return node.asString();
    }
    if (node.isNumber()) {
      return node.numberValue();
    }
    if (node.isBoolean()) {
      return node.booleanValue();
    }
    return node.toString();
  }

  private static RdapJsonException wrongType(String key, String type) {
    return new RdapJsonException("JSONObject[" + quote(key) + "] is not a " + type + ".");
  }

  public static String numberToString(Number number) {
    String string = number.toString();
    if (string.indexOf('.') > 0 && string.indexOf('e') < 0 && string.indexOf('E') < 0) {
      while (string.endsWith("0")) {
        string = string.substring(0, string.length() - 1);
      }
      if (string.endsWith(".")) {
        string = string.substring(0, string.length() - 1);
      }
    }
    return string;
  }

  public static String quote(String string) {
    StringBuilder sb = new StringBuilder();
    quote(string, sb);
    return sb.toString();
  }

  private static void quote(String string, StringBuilder w) {
    if (string == null || string.isEmpty()) {
      w.append("\"\"");
      return;
    }
    char b;
    char c = 0;
    w.append('"');
    for (int i = 0; i < string.length(); i++) {
      b = c;
      c = string.charAt(i);
      switch (c) {
        case '\\', '"' -> w.append('\\').append(c);
        case '/' -> {
          if (b == '<') {
            w.append('\\');
          }
          w.append(c);
        }
        case '\b' -> w.append("\\b");
        case '\t' -> w.append("\\t");
        case '\n' -> w.append("\\n");
        case '\f' -> w.append("\\f");
        case '\r' -> w.append("\\r");
        default -> {
          if (c < ' ' || (c >= '\u0080' && c < '\u00a0') || (c >= '\u2000' && c < '\u2100')) {
            String hhhh = Integer.toHexString(c);
            w.append("\\u").append("0000", 0, 4 - hhhh.length()).append(hhhh);
          } else {
            w.append(c);
          }
        }
      }
    }
    w.append('"');
  }
}
