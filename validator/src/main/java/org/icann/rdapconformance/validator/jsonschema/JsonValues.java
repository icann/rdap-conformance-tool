package org.icann.rdapconformance.validator.jsonschema;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;

/**
 * Value helpers reproducing the legacy (org.json based) value semantics used in validation
 * messages and comparisons.
 */
final class JsonValues {

  private JsonValues() {
  }

  static boolean isNull(JsonNode node) {
    return node == null || node.isNull() || node.isMissingNode();
  }

  /**
   * Converts a node to plain Java values (maps, lists, numbers, strings, booleans, null).
   */
  static Object toJava(JsonNode node) {
    if (isNull(node)) {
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

  /**
   * Simple class name of the legacy Java representation of the node.
   */
  static String typeName(JsonNode node) {
    if (isNull(node)) {
      return "Null";
    }
    if (node.isObject()) {
      return "JSONObject";
    }
    if (node.isArray()) {
      return "JSONArray";
    }
    if (node.isString()) {
      return "String";
    }
    if (node.isBoolean()) {
      return "Boolean";
    }
    if (node.isNumber()) {
      return node.numberValue().getClass().getSimpleName();
    }
    return node.getClass().getSimpleName();
  }

  /**
   * {@code String.valueOf(subject)} of the legacy Java representation.
   */
  static String subjectToString(JsonNode node) {
    return RdapJson.valueToString(node);
  }

  static boolean deepEquals(JsonNode a, JsonNode b) {
    if (isNull(a) || isNull(b)) {
      return isNull(a) && isNull(b);
    }
    if (a.isNumber() && b.isNumber()) {
      return numberEquals(a.numberValue(), b.numberValue());
    }
    if (a.isObject() && b.isObject()) {
      if (!a.propertyNames().containsAll(b.propertyNames())
          || a.size() != b.size()) {
        return false;
      }
      for (String key : a.propertyNames()) {
        if (!deepEquals(a.get(key), b.get(key))) {
          return false;
        }
      }
      return true;
    }
    if (a.isArray() && b.isArray()) {
      if (a.size() != b.size()) {
        return false;
      }
      for (int i = 0; i < a.size(); i++) {
        if (!deepEquals(a.get(i), b.get(i))) {
          return false;
        }
      }
      return true;
    }
    if (a.isString() && b.isString()) {
      return a.asString().equals(b.asString());
    }
    if (a.isBoolean() && b.isBoolean()) {
      return a.booleanValue() == b.booleanValue();
    }
    return false;
  }

  static boolean numberEquals(Number a, Number b) {
    if (a.getClass() == b.getClass()) {
      return a.equals(b);
    }
    return compare(a, b) == 0;
  }

  static int compare(Number a, Number b) {
    return toBigDecimal(a).compareTo(toBigDecimal(b));
  }

  static BigDecimal toBigDecimal(Number number) {
    if (number instanceof BigDecimal) {
      return (BigDecimal) number;
    } else if (number instanceof BigInteger) {
      return new BigDecimal((BigInteger) number);
    } else if (number instanceof Integer || number instanceof Long) {
      return new BigDecimal(number.longValue());
    }
    return BigDecimal.valueOf(number.doubleValue());
  }
}
