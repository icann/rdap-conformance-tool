package org.icann.rdapconformance.validator.json;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.NullNode;

public class RdapJsonTest {

  @Test
  public void legacySerialization_EscapingAndNumbers() {
    JsonNode node = RdapJson.parse(
        "{\"a\":\"</x>\\u0001\\u0085\\u2028é\\\"\\\\\\t\",\"b\":1.50,\"c\":1e5,\"d\":-12,"
            + "\"e\":12345678901234,\"f\":[true,null,{}],\"g\":\"\"}");
    assertThat(RdapJson.query(node, "#/a").asString()).isEqualTo("</x>\u0001\u0085\u2028é\"\\\t");
    assertThat(RdapJson.toLegacyString(node.get("a")))
        .isEqualTo("\"<\\/x>\\u0001\\u0085\\u2028é\\\"\\\\\\t\"");
    assertThat(RdapJson.toLegacyString(node.get("b"))).isEqualTo("1.5");
    assertThat(RdapJson.toLegacyString(node.get("c"))).isEqualTo("1E+5");
    assertThat(RdapJson.toLegacyString(node.get("f"))).isEqualTo("[true,null,{}]");
    assertThat(RdapJson.toLegacyString(node.get("g"))).isEqualTo("\"\"");
    assertThat(RdapJson.valueToString(node.get("g"))).isEmpty();
    assertThat(RdapJson.valueToString(null)).isEqualTo("null");
  }

  @Test
  public void parse_RejectsDuplicateKeys() {
    assertThatThrownBy(() -> RdapJson.parse("{\"a\":1,\"a\":2}"))
        .hasMessageContaining("Duplicate");
  }

  @Test
  public void query_LegacyPointerSemantics() {
    JsonNode node = RdapJson.parse("{\"a\":[{\"b\":1}],\"c d\":2}");
    assertThat(RdapJson.query(node, "#/a/0/b").intValue()).isEqualTo(1);
    assertThat(RdapJson.query(node, "#/c%20d").intValue()).isEqualTo(2);
    assertThat(RdapJson.query(node, "#/missing")).isNull();
    assertThatThrownBy(() -> RdapJson.query(node, "#/a/1")).isInstanceOf(RdapJsonException.class);
    assertThatThrownBy(() -> RdapJson.query(node, "#/a/x")).isInstanceOf(RdapJsonException.class);
    assertThatThrownBy(() -> RdapJson.query(node, "#/missing/x"))
        .isInstanceOf(RdapJsonException.class);
    assertThat(RdapJson.optQuery(node, "#/a/1")).isNull();
  }

  /**
   * Golden check on the whole RDAP fixtures corpus: every value reachable through a JSON pointer
   * must serialize (and list its keys) exactly like org.json did. The expected outputs were
   * produced with org.json and stored in {@value #LEGACY_GOLDEN}.
   */
  @Test
  public void legacySerialization_MatchesOrgJsonOnCorpus() throws Exception {
    Map<String, List<String>> golden = readGolden();
    int compared = 0;
    List<String> mismatches = new ArrayList<>();
    try (InputStream in = getClass().getResourceAsStream("/corpus/fixtures.zip");
        ZipInputStream zip = new ZipInputStream(in)) {
      ZipEntry entry;
      while ((entry = zip.getNextEntry()) != null) {
        if (entry.isDirectory()) {
          continue;
        }
        String content = new String(zip.readAllBytes(), StandardCharsets.UTF_8);
        List<String> expected = golden.get(entry.getName());
        if (expected == null) {
          continue;
        }
        JsonNode node;
        try {
          node = RdapJson.parse(content);
        } catch (Exception e) {
          mismatches.add(entry.getName() + ": jackson failed " + e.getMessage());
          continue;
        }
        compared++;
        List<String> actual = new ArrayList<>();
        walk("", node, actual);
        if (!expected.equals(actual)) {
          for (int i = 0; i < Math.max(expected.size(), actual.size()); i++) {
            String e = i < expected.size() ? expected.get(i) : null;
            String a = i < actual.size() ? actual.get(i) : null;
            if (!java.util.Objects.equals(e, a)) {
              mismatches.add(entry.getName() + " " + (e != null ? e : a).split("\t", 3)[1]);
              break;
            }
          }
        }
      }
    }
    assertThat(compared).isGreaterThan(1000).isEqualTo(golden.size());
    assertThat(mismatches).isEmpty();
  }

  private static final String LEGACY_GOLDEN = "/json/legacy-serialization-golden.txt.gz";

  private Map<String, List<String>> readGolden() throws Exception {
    Map<String, List<String>> golden = new java.util.HashMap<>();
    try (InputStream in = getClass().getResourceAsStream(LEGACY_GOLDEN);
        java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(
            new java.util.zip.GZIPInputStream(in), StandardCharsets.UTF_8))) {
      List<String> current = null;
      String line;
      while ((line = reader.readLine()) != null) {
        if (line.startsWith("F\t")) {
          current = new ArrayList<>();
          golden.put(unescape(line.substring(2)), current);
        } else {
          current.add(line);
        }
      }
    }
    return golden;
  }

  private void walk(String pointer, JsonNode node, List<String> lines) {
    lines.add(valueLine(pointer, RdapJson.valueToString(node)));
    if (node.isObject()) {
      List<String> legacyKeys = new ArrayList<>();
      RdapJson.legacyKeys(node).forEach(legacyKeys::add);
      lines.add(keysLine(pointer, legacyKeys));
      for (String key : new java.util.TreeSet<>(node.propertyNames())) {
        walk(childPointer(pointer, key), node.get(key), lines);
      }
    } else if (node.isArray()) {
      for (int i = 0; i < node.size(); i++) {
        walk(pointer + "/" + i, node.get(i), lines);
      }
    }
  }

  static String childPointer(String pointer, String key) {
    return pointer + "/" + key.replace("~", "~0").replace("/", "~1");
  }

  static String valueLine(String pointer, String value) {
    return "V\t" + escape(pointer) + "\t" + escape(value);
  }

  static String keysLine(String pointer, List<String> keys) {
    StringBuilder sb = new StringBuilder("K\t").append(escape(pointer)).append('\t');
    for (String key : keys) {
      sb.append(escape(key)).append('\t');
    }
    return sb.toString();
  }

  static String escape(String s) {
    StringBuilder sb = new StringBuilder(s.length());
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      switch (c) {
        case '\\' -> sb.append("\\\\");
        case '\t' -> sb.append("\\t");
        case '\n' -> sb.append("\\n");
        case '\r' -> sb.append("\\r");
        default -> sb.append(c);
      }
    }
    return sb.toString();
  }

  private static String unescape(String s) {
    StringBuilder sb = new StringBuilder(s.length());
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == '\\' && i + 1 < s.length()) {
        char n = s.charAt(++i);
        sb.append(n == 't' ? '\t' : n == 'n' ? '\n' : n == 'r' ? '\r' : n);
      } else {
        sb.append(c);
      }
    }
    return sb.toString();
  }

  @Test
  public void legacyAccessors_MatchOrgJsonSemantics() {
    JsonNode o = RdapJson.parse("{\"s\":\"x\",\"n\":1.50,\"z\":null,\"a\":[1,null,\"b\"],\"o\":{\"k\":true}}");
    assertThat(RdapJson.isNull(o, "z")).isTrue();
    assertThat(RdapJson.isNull(o, "missing")).isTrue();
    assertThat(RdapJson.isNull(null, "s")).isTrue();
    assertThat(RdapJson.isNull(o, "s")).isFalse();
    assertThat(RdapJson.optString(o, "s")).isEqualTo("x");
    assertThat(RdapJson.optString(o, "n")).isEqualTo("1.50");
    assertThat(RdapJson.optString(o, "z")).isEmpty();
    assertThat(RdapJson.optString(o, "missing", "d")).isEqualTo("d");
    assertThat(RdapJson.optString(o, "o")).isEqualTo("{\"k\":true}");
    assertThat(RdapJson.getString(o, "s")).isEqualTo("x");
    assertThatThrownBy(() -> RdapJson.getString(o, "n"))
        .isInstanceOf(RdapJsonException.class).hasMessage("JSONObject[\"n\"] is not a string.");
    assertThatThrownBy(() -> RdapJson.getString(o, "missing"))
        .isInstanceOf(RdapJsonException.class).hasMessage("JSONObject[\"missing\"] not found.");
    assertThatThrownBy(() -> RdapJson.get(o, null)).isInstanceOf(RdapJsonException.class);
    assertThat(RdapJson.get(o, "z").isNull()).isTrue();
    assertThat(RdapJson.getArray(o, "a").size()).isEqualTo(3);
    assertThatThrownBy(() -> RdapJson.getArray(o, "o")).hasMessage("JSONObject[\"o\"] is not a JSONArray.");
    assertThat(RdapJson.getObject(o, "o").has("k")).isTrue();
    assertThatThrownBy(() -> RdapJson.getObject(o, "a")).hasMessage("JSONObject[\"a\"] is not a JSONObject.");
    assertThat(RdapJson.optArray(o, "a")).isNotNull();
    assertThat(RdapJson.optArray(o, "o")).isNull();
    assertThat(RdapJson.optArray(null, "a")).isNull();
    assertThat(RdapJson.optObject(o, "o")).isNotNull();
    assertThat(RdapJson.optObject(o, "s")).isNull();
    assertThat(RdapJson.optObject(null, "o")).isNull();
    Object plain = RdapJson.toJava(o);
    assertThat(plain).isInstanceOf(java.util.HashMap.class);
    Map<?, ?> map = (Map<?, ?>) plain;
    assertThat(map.get("s")).isEqualTo("x");
    assertThat(map.get("z")).isNull();
    assertThat(map.get("a")).isEqualTo(java.util.Arrays.asList(1, null, "b"));
    assertThat(map.get("o")).isEqualTo(Map.of("k", true));
    assertThat(RdapJson.toJava(null)).isNull();
  }

  @Test
  public void toLegacyStringOfJavaValuesMatchesOrgJsonIndentedOutput() {
    Map<String, Object> map = new java.util.LinkedHashMap<>();
    map.put("f", List.of("x"));
    map.put("e", java.net.URI.create("http://x/y"));
    map.put("d", tools.jackson.databind.node.NullNode.getInstance());
    map.put("c", null);
    map.put("b", List.of(1, 2));
    map.put("a", 1);

    assertThat(RdapJson.toLegacyString(map, 2)).isEqualTo(
        "{\n  \"a\": 1,\n  \"b\": [\n    1,\n    2\n  ],\n  \"d\": null,\n"
            + "  \"e\": \"http://x/y\",\n  \"f\": [\"x\"]\n}");
    assertThat(RdapJson.toLegacyString(map, 0))
        .isEqualTo("{\"a\":1,\"b\":[1,2],\"d\":null,\"e\":\"http://x/y\",\"f\":[\"x\"]}");
    assertThat(RdapJson.toLegacyString(Map.of("k", "</v"), 4)).isEqualTo("{\"k\": \"<\\/v\"}");
    assertThat(RdapJson.toLegacyString(List.of(), 2)).isEqualTo("[]");
    assertThat(RdapJson.toLegacyString(Map.of(), 2)).isEqualTo("{}");
  }

  @Test
  public void asLegacyTextMatchesJackson2AsText() {
    JsonNode node = RdapJson.parse("{\"o\":{\"x\":1},\"a\":[1],\"s\":\"S\",\"i\":5,\"b\":true,\"n\":null}");

    assertThat(RdapJson.asLegacyText(node.get("o"))).isEmpty();
    assertThat(RdapJson.asLegacyText(node.get("a"))).isEmpty();
    assertThat(RdapJson.asLegacyText(node.get("s"))).isEqualTo("S");
    assertThat(RdapJson.asLegacyText(node.get("i"))).isEqualTo("5");
    assertThat(RdapJson.asLegacyText(node.get("b"))).isEqualTo("true");
    assertThat(RdapJson.asLegacyText(node.get("n"))).isEqualTo("null");
    assertThat(RdapJson.asLegacyText(node.path("missing"))).isEmpty();
  }

  private enum Sample { A }

  @Test
  public void parseAndPointer_EdgeCases_MatchOrgJson() {
    assertThatThrownBy(() -> RdapJson.parse(null)).isInstanceOf(RdapJsonException.class);
    assertThatThrownBy(() -> RdapJson.parse("  ")).isInstanceOf(RdapJsonException.class);
    assertThatThrownBy(() -> RdapJson.parseObject("[1]"))
        .isInstanceOf(RdapJsonException.class).hasMessage("A JSONObject text must begin with '{'");
    assertThatThrownBy(() -> RdapJson.parseArray("{}"))
        .isInstanceOf(RdapJsonException.class).hasMessage("A JSONArray text must start with '['");
    assertThat(RdapJson.parseArray("[1]").size()).isEqualTo(1);

    JsonNode doc = RdapJson.parse("{\"a\":[1],\"a b\":{\"\":5}}");
    assertThatThrownBy(() -> RdapJson.query(doc, "/a/-1"))
        .isInstanceOf(RdapJsonException.class).hasMessage("Error reading value at index position -1");
    assertThat(RdapJson.query(doc, "#/a%20b/").intValue()).isEqualTo(5);
    assertThatThrownBy(() -> RdapJson.query(doc, "#/a%20b//"))
        .isInstanceOf(RdapJsonException.class)
        .hasMessage("value [5] is not an array or object therefore its key  cannot be resolved");
    assertThat(RdapJson.optQuery(doc, "/a/0/x")).isNull();
    assertThat(RdapJson.optQuery(doc, "/a/0").intValue()).isEqualTo(1);
    assertThat(RdapJson.query(doc, "#")).isSameAs(doc);
    assertThatThrownBy(() -> RdapJson.query(doc, null)).isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> RdapJson.query(doc, "a"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void legacyIndentedSerialization_PlainJavaValues_MatchOrgJson() {
    List<Object> values = new ArrayList<>(java.util.Arrays.asList(
        null, new int[] {1, 2}, Sample.A, new java.math.BigDecimal("1.000"), "\b\f\r"));
    assertThat(RdapJson.toLegacyString(values, 0)).isEqualTo("[null,[1,2],\"A\",1,\"\\b\\f\\r\"]");
    Map<Object, Object> nullKey = new java.util.HashMap<>();
    nullKey.put(null, 1);
    assertThatThrownBy(() -> RdapJson.toLegacyString(nullKey, 2)).isInstanceOf(NullPointerException.class);
  }

  /**
   * Results-file serialization check: RdapJson.toLegacyString(fileMap, 4) must be byte-identical
   * to the former {@code new JSONObject(fileMap).toString(4)}. {@value #RESULTS_FILE_GOLDEN} is
   * that org.json 20201115 output for the map below (with JSONObject.NULL in place of NullNode).
   */
  @Test
  public void toLegacyStringMatchesOrgJsonForResultsFileMap() throws Exception {
    String expected;
    try (InputStream in = getClass().getResourceAsStream(RESULTS_FILE_GOLDEN)) {
      expected = new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }

    assertThat(RdapJson.toLegacyString(resultsFileMap(), 4)).isEqualTo(expected);
  }

  private static final String RESULTS_FILE_GOLDEN = "/json/results-file-golden.json";

  private static Map<String, Object> resultsFileMap() {
    List<Map<String, Object>> errors = new ArrayList<>();
    for (int i = 0; i < 3; i++) {
      Map<String, Object> error = new HashMap<>();
      error.put("code", -12300 - i);
      error.put("value", "#/entities/" + i + "/vcardArray:[\"vcard\",[[\"fn\",{},\"text\",\"\u00e9 </x> \\\" \u2028\"]]]");
      error.put("message", "The value for the JSON name value is not a syntactically valid vcardArray.");
      error.put("receivedHttpStatusCode", i == 0 ? NullNode.getInstance() : 200 + i);
      error.put("queriedURI", i == 1 ? NullNode.getInstance() : "https://example.com/domain/test.example?x=1&y=/");
      error.put("acceptMediaType", "application/rdap+json");
      error.put("httpMethod", "GET");
      error.put("serverIpAddress", i == 2 ? NullNode.getInstance() : "2001:db8::1");
      error.put("notes", null);
      errors.add(error);
    }
    Map<String, Object> results = new HashMap<>();
    results.put("error", errors);
    results.put("warning", new ArrayList<>());
    results.put("ignore", List.of(-2323, -2345, -2346));
    results.put("notes", List.of("Developed by ICANN.", "Line with \t tab"));

    Map<String, Object> fileMap = new HashMap<>();
    fileMap.put("definitionIdentifier", "gTLD Profile Version 1.0");
    fileMap.put("testedURI", URI.create("https://example.com/domain/test.example"));
    fileMap.put("testedDate", "2026-12-14T12:00:00.123456Z");
    fileMap.put("groupOK", List.of("stdRdapDomainLookupValidation", "tigSection_1_8_Validation"));
    fileMap.put("groupErrorWarning", List.of());
    fileMap.put("results", results);
    fileMap.put("gtldRegistrar", true);
    fileMap.put("gtldRegistry", false);
    fileMap.put("thinRegistry", false);
    fileMap.put("rdapProfileFebruary2024", true);
    fileMap.put("additionalConformanceQueries", false);
    fileMap.put("noIpv4", false);
    fileMap.put("noIpv6", true);
    fileMap.put("conformanceToolVersion", null);
    fileMap.put("buildDate", "2026-12-14");
    return fileMap;
  }
}
