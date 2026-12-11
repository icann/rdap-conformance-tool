package org.icann.rdapconformance.validator.util;

import java.lang.reflect.Array;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Collection;
import java.util.Map;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.json.RdapJsonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * Test helpers to navigate and build mutable Jackson trees with the semantics of the legacy
 * org.json fixtures code ({@code getJSONArray}/{@code getJSONObject} chains and value wrapping).
 */
public final class TestJson {

  private TestJson() {
  }

  /**
   * Follows {@code path} (String keys and int indexes) from {@code root}, failing like
   * {@code getJSONObject}/{@code getJSONArray} on missing members or wrong types.
   */
  public static ArrayNode array(JsonNode root, Object... path) {
    JsonNode node = navigate(root, path);
    if (!node.isArray()) {
      throw new RdapJsonException("Value at " + describe(path) + " is not a JSONArray.");
    }
    return (ArrayNode) node;
  }

  public static ObjectNode object(JsonNode root, Object... path) {
    JsonNode node = navigate(root, path);
    if (!node.isObject()) {
      throw new RdapJsonException("Value at " + describe(path) + " is not a JSONObject.");
    }
    return (ObjectNode) node;
  }

  private static JsonNode navigate(JsonNode root, Object... path) {
    JsonNode current = root;
    for (Object step : path) {
      JsonNode next;
      if (step instanceof Integer index) {
        if (!current.isArray() || index < 0 || index >= current.size()) {
          throw new RdapJsonException("JSONArray[" + index + "] not found.");
        }
        next = current.get(index);
      } else {
        next = RdapJson.get(current, (String) step);
      }
      current = next;
    }
    return current;
  }

  private static String describe(Object... path) {
    return java.util.Arrays.toString(path);
  }

  /**
   * Converts a Java value like {@code JSONObject.wrap} does: maps become objects (entries with a
   * {@code null} value are dropped), collections and arrays become arrays ({@code null} items are
   * kept as JSON null), JSON nodes are used as they are.
   */
  public static JsonNode wrap(Object value) {
    JsonNodeFactory factory = RdapJson.MAPPER.getNodeFactory();
    if (value == null) {
      return factory.nullNode();
    }
    if (value instanceof JsonNode node) {
      return node;
    }
    if (value instanceof Map<?, ?> map) {
      ObjectNode object = factory.objectNode();
      for (Map.Entry<?, ?> e : map.entrySet()) {
        if (e.getValue() != null) {
          object.set(String.valueOf(e.getKey()), wrap(e.getValue()));
        }
      }
      return object;
    }
    if (value instanceof Collection<?> collection) {
      ArrayNode array = factory.arrayNode();
      collection.forEach(item -> array.add(wrap(item)));
      return array;
    }
    if (value.getClass().isArray()) {
      ArrayNode array = factory.arrayNode();
      for (int i = 0; i < Array.getLength(value); i++) {
        array.add(wrap(Array.get(value, i)));
      }
      return array;
    }
    if (value instanceof String s) {
      return factory.stringNode(s);
    }
    if (value instanceof Boolean b) {
      return factory.booleanNode(b);
    }
    if (value instanceof Integer || value instanceof Short || value instanceof Byte) {
      return factory.numberNode(((Number) value).intValue());
    }
    if (value instanceof Long l) {
      return factory.numberNode(l);
    }
    if (value instanceof Double d) {
      return factory.numberNode(d);
    }
    if (value instanceof Float f) {
      return factory.numberNode(f);
    }
    if (value instanceof BigDecimal d) {
      return factory.numberNode(d);
    }
    if (value instanceof BigInteger i) {
      return factory.numberNode(i);
    }
    if (value instanceof Enum<?> e) {
      return factory.stringNode(e.name());
    }
    return factory.stringNode(value.toString());
  }

  /**
   * {@code new JSONObject(map)}.
   */
  public static ObjectNode objectFromMap(Map<?, ?> map) {
    return (ObjectNode) wrap(map);
  }

  /**
   * {@code JSONArray.put(index, value)}: replaces an existing element, or appends after padding
   * the array with JSON nulls when {@code index} is beyond its end.
   */
  public static ArrayNode put(ArrayNode array, int index, Object value) {
    if (index < 0) {
      throw new RdapJsonException("JSONArray[" + index + "] not found.");
    }
    if (index < array.size()) {
      array.set(index, wrap(value));
      return array;
    }
    while (array.size() < index) {
      array.addNull();
    }
    array.add(wrap(value));
    return array;
  }
}
